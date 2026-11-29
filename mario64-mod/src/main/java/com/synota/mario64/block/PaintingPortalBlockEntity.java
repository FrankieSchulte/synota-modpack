package com.synota.mario64.block;

import com.synota.mario64.dimension.Sm64Dimension;
import com.synota.mario64.dimension.Sm64Warper;
import com.synota.mario64.network.PaintingSplashPacket;
import com.synota.mario64.network.Sm64ActSelectPacket;
import com.synota.mario64.network.Sm64Network;
import com.synota.mario64.network.Sm64ParticlePacket;
import com.synota.mario64.network.Sm64TransitionPacket;
import com.synota.mario64.registry.ModBlocks;
import com.synota.mario64.registry.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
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
 *  - Multiplayer-safe non-stacking proximity wobble: tracks the single closest player (local OR remote)
 *    so ALL players see the painting smoothly wobble & bulge whenever anyone approaches, without ever
 *    stacking amplitude when multiple players crowd or jump in together!
 *  - Cooldown-gated, merged splash ripples on dive-in so simultaneous jumps never blow up the surface!
 */
public class PaintingPortalBlockEntity extends BlockEntity {
    public static final class Ripple {
        public float u;
        public float v;
        public long startTimeMs;
        public float strength;

        public Ripple(float u, float v, long startTimeMs, float strength) {
            this.u = u;
            this.v = v;
            this.startTimeMs = startTimeMs;
            this.strength = strength;
        }
    }

    private final List<Ripple> ripples = new ArrayList<>();
    private long lastServerSplashTick = -999L;

    // Client-side smoothed single-source proximity wobble (strictly capped in [0, 1] -> never stacks!)
    private float proximityStrength = 0.0f;
    private float prevProximityStrength = 0.0f;
    private float proximityU = 0.5f;
    private float proximityV = 0.5f;

    // Optional generalized multi-course painting metadata (defaults cleanly to "bob" for bobomb portal, "courtyard" for Overworld)
    private String courseId = "";
    private String paintingKey = "";
    private float customHalfSize = -1.0f;

    public PaintingPortalBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlocks.PAINTING_PORTAL_BE.get(), pos, state);
    }

    public boolean isBobombCourse() {
        return getBlockState().getBlock() instanceof PaintingPortalBlock p && p.isBobombCourse();
    }

    public String getCourseId() {
        if (!courseId.isEmpty()) {
            return courseId;
        }
        return isBobombCourse() ? "bob" : "courtyard";
    }

    public String getPaintingKey() {
        if (!paintingKey.isEmpty()) {
            return paintingKey;
        }
        return isBobombCourse() ? "bob" : "";
    }

    public void configureCourse(String courseId, String paintingKey, float halfSize) {
        this.courseId = (courseId == null) ? "" : courseId;
        this.paintingKey = (paintingKey == null) ? "" : paintingKey;
        this.customHalfSize = halfSize;
        setChanged();
    }

    /** Half-width/height in blocks of the rendered liquid canvas (2.79 -> exact 1:1 614-unit SM64 painting, 1.5 -> 3x3 in Overworld). */
    public float getCanvasHalfSize() {
        if (customHalfSize > 0.1f) {
            return customHalfSize;
        }
        return isBobombCourse() ? 2.79f : 1.5f;
    }

    @Override
    protected void saveAdditional(net.minecraft.nbt.CompoundTag tag) {
        super.saveAdditional(tag);
        if (!courseId.isEmpty()) tag.putString("CourseId", courseId);
        if (!paintingKey.isEmpty()) tag.putString("PaintingKey", paintingKey);
        if (customHalfSize > 0.1f) tag.putFloat("HalfSize", customHalfSize);
    }

    @Override
    public void load(net.minecraft.nbt.CompoundTag tag) {
        super.load(tag);
        courseId = tag.getString("CourseId");
        paintingKey = tag.getString("PaintingKey");
        customHalfSize = tag.contains("HalfSize") ? tag.getFloat("HalfSize") : -1.0f;
    }

    @Override
    public net.minecraft.nbt.CompoundTag getUpdateTag() {
        net.minecraft.nbt.CompoundTag tag = super.getUpdateTag();
        saveAdditional(tag);
        return tag;
    }

    public float getProximityStrength(float partialTick) {
        return Mth.lerp(partialTick, prevProximityStrength, proximityStrength);
    }

    public float getProximityU() {
        return proximityU;
    }

    public float getProximityV() {
        return proximityV;
    }

    /**
     * Adds a splash ripple without stacking: merges into any ripple created within the last 300ms
     * using max(strength) and caps total concurrent ripples to 4!
     */
    public void addRipple(float u, float v, float strength) {
        long now = System.currentTimeMillis();
        float cu = Mth.clamp(u, 0.05f, 0.95f);
        float cv = Mth.clamp(v, 0.05f, 0.95f);
        float clampedStrength = Mth.clamp(strength, 0.0f, 1.5f);

        for (Ripple existing : ripples) {
            if (now - existing.startTimeMs < 300L) {
                existing.strength = Math.max(existing.strength, clampedStrength);
                existing.u = Mth.lerp(0.35f, existing.u, cu);
                existing.v = Mth.lerp(0.35f, existing.v, cv);
                return;
            }
        }
        ripples.add(new Ripple(cu, cv, now, clampedStrength));
        if (ripples.size() > 4) {
            ripples.remove(0);
        }
    }

    public List<Ripple> getActiveRipples(long nowMs) {
        Iterator<Ripple> it = ripples.iterator();
        while (it.hasNext()) {
            if (nowMs - it.next().startTimeMs > 2400L) {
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
        // Tight canvas entry depth (0.85 blocks) so walking near the wall ONLY wobbles without triggering entry!
        AABB canvasBox = computePortalAABB(pos, facing, half, be.isBobombCourse() ? 0.85 : 0.72);
        double senseRadius = be.isBobombCourse() ? 5.2 : 3.8;
        AABB senseBox = computePortalAABB(pos, facing, half + 1.4f, senseRadius);

        if (level.isClientSide) {
            // Multiplayer-safe proximity wobble: tracks the SINGLE closest player (local OR remote!)
            // so wobble strength is ALWAYS in [0, 1] and NEVER stacks when multiple players gather!
            be.prevProximityStrength = be.proximityStrength;
            Vec3 canvasCenter = new Vec3(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5);
            List<Player> nearby = level.getEntitiesOfClass(Player.class, senseBox, p -> !p.isSpectator() && p.isAlive());

            Player closest = null;
            double bestDistSq = Double.MAX_VALUE;
            for (Player p : nearby) {
                double dSq = p.position().add(0, p.getBbHeight() * 0.5, 0).distanceToSqr(canvasCenter);
                if (dSq < bestDistSq) {
                    bestDistSq = dSq;
                    closest = p;
                }
            }

            if (closest != null) {
                double dist = Math.sqrt(bestDistSq);
                float targetProx = Mth.clamp((float) (1.0 - (dist / (senseRadius + half * 0.55))), 0.0f, 1.0f);
                // Smooth quadratic falloff matching SM64's painting_update_floors_near_mario proximity curve!
                targetProx = Mth.sqrt(targetProx);
                float[] uv = projectToCanvasUV(pos, facing, half, closest.position().add(0, closest.getBbHeight() * 0.5, 0));
                be.proximityStrength = Mth.lerp(0.18f, be.proximityStrength, targetProx);
                be.proximityU = Mth.lerp(0.22f, be.proximityU, uv[0]);
                be.proximityV = Mth.lerp(0.22f, be.proximityV, uv[1]);
            } else {
                be.proximityStrength = Mth.lerp(0.12f, be.proximityStrength, 0.0f);
                if (be.proximityStrength < 0.005f) {
                    be.proximityStrength = 0.0f;
                }
            }
            return;
        }

        // Server-side splash & warp detection
        if (!(level instanceof ServerLevel serverLevel)) {
            return;
        }
        List<ServerPlayer> jumpers = serverLevel.getEntitiesOfClass(ServerPlayer.class, canvasBox);
        long nowTick = serverLevel.getGameTime();
        for (ServerPlayer player : jumpers) {
            if (player.isSpectator() || !Sm64Warper.canWarpNow(player)) {
                continue;
            }
            String targetCourse = be.getCourseId();
            if (!"courtyard".equals(targetCourse)) {
                // Authentic 1996 SM64: Mario MUST jump into a course painting (walking near the wall only ripples it!)
                double minJumpY = (pos.getY() + 0.5) - half + 0.20;
                boolean jumpedIn = !player.onGround() || player.getY() >= minJumpY;
                if (!jumpedIn) {
                    continue;
                }
            }
            Vec3 center = player.position().add(0, player.getBbHeight() * 0.5, 0);
            float[] uv = projectToCanvasUV(pos, facing, half, center);

            // Cooldown-gated splash broadcast so simultaneous multiplayer dives never stack!
            if (nowTick - be.lastServerSplashTick >= 10L) {
                be.lastServerSplashTick = nowTick;
                Sm64Network.sendAround(serverLevel, pos, 48.0, new PaintingSplashPacket(pos, uv[0], uv[1], 1.35f));

                Vec3 out = Vec3.atLowerCornerOf(facing.getNormal()).scale(0.35);
                Sm64ParticlePacket.send(serverLevel, Sm64ParticlePacket.WATER_SPLASH,
                        center.x + out.x, center.y, center.z + out.z, 8, 0.9f, 1.15f);
                Sm64ParticlePacket.send(serverLevel, Sm64ParticlePacket.SPARKLE,
                        center.x + out.x, center.y, center.z + out.z, 8, 0.95f, 0.95f, 0xFFF2A6);
                serverLevel.playSound(null, pos, ModSounds.PAINTING_SPLASH.get(), SoundSource.BLOCKS, 1.0f, 1.0f);
            }

            if (!"courtyard".equals(targetCourse)) {
                // Authentic 1996 SM64: jumping into any Course Painting plays splash dive-in -> Star Select Screen!
                Sm64Warper.markExtendedWarpCooldown(player, 2200L);
                Sm64Warper.syncHudToPlayer(player, serverLevel);
                Sm64Network.sendToPlayer(player, new Sm64ActSelectPacket(Sm64ActSelectPacket.S2C_OPEN_STAR_SELECT, 0, targetCourse));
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
