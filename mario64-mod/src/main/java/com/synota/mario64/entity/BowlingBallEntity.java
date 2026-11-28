package com.synota.mario64.entity;

import com.synota.mario64.dimension.Sm64Dimension;
import com.synota.mario64.network.Sm64HealthPacket;
import com.synota.mario64.network.Sm64Network;
import com.synota.mario64.registry.ModSounds;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkHooks;

import java.util.List;

/**
 * Authentic 1996 SM64 Rolling Iron Bowling Ball (bhv_bowling_ball / bob_seg7_metal_ball_path0)!
 *  - Mode 0 (MOUNTAIN_PATH): rolls continuously down all 18 exact waypoints of Bob-omb Mountain,
 *    bursts cleanly into smoke at the bottom, and respawns at the summit chute.
 *  - Mode 1 (PIT_PATROL): patrols back and forth around its Bob-omb Battlefield pit anchor.
 * Deals authentic 2-wedge SM64 knockback damage via Sm64HealthPacket on player contact!
 */
public class BowlingBallEntity extends Entity {
    public static final int MODE_MOUNTAIN_PATH = 0;
    public static final int MODE_PIT_PATROL = 1;

    private static final EntityDataAccessor<Integer> DATA_MODE =
            SynchedEntityData.defineId(BowlingBallEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_PHASE =
            SynchedEntityData.defineId(BowlingBallEntity.class, EntityDataSerializers.INT);

    private Vec3 homeAnchor = null;
    private int waypointIdx = 0;
    private float segProgress = 0.0f;
    private int respawnDelay = 0;
    private int hitCooldown = 0;

    public BowlingBallEntity(EntityType<? extends BowlingBallEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    public void configureMountainPath(int startPhase) {
        this.entityData.set(DATA_MODE, MODE_MOUNTAIN_PATH);
        this.entityData.set(DATA_PHASE, startPhase);
        this.waypointIdx = startPhase % Math.max(1, Sm64Dimension.BOWLING_BALL_PATH0.length - 1);
        this.segProgress = 0.0f;
        Vec3 start = Sm64Dimension.BOWLING_BALL_PATH0[this.waypointIdx];
        this.setPos(start.x, start.y + 0.95, start.z);
    }

    public void configurePitPatrol(Vec3 anchor, int phase) {
        this.entityData.set(DATA_MODE, MODE_PIT_PATROL);
        this.entityData.set(DATA_PHASE, phase);
        this.homeAnchor = anchor;
        this.setPos(anchor.x, anchor.y + 0.95, anchor.z);
    }

    public int getMode() {
        return this.entityData.get(DATA_MODE);
    }

    @Override
    protected void defineSynchedData() {
        this.entityData.define(DATA_MODE, MODE_MOUNTAIN_PATH);
        this.entityData.define(DATA_PHASE, 0);
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide) {
            return;
        }
        if (!(this.level() instanceof ServerLevel sl)) {
            return;
        }
        if (hitCooldown > 0) {
            hitCooldown--;
        }

        if (getMode() == MODE_MOUNTAIN_PATH) {
            tickMountainPath(sl);
        } else {
            tickPitPatrol(sl);
        }

        // Check player collision (authentic 2-wedge SM64 heavy bowling ball hit!)
        if (hitCooldown == 0 && respawnDelay == 0) {
            AABB hitBox = this.getBoundingBox().inflate(0.55);
            List<ServerPlayer> players = sl.getEntitiesOfClass(ServerPlayer.class, hitBox,
                    p -> !p.isCreative() && !p.isSpectator() && p.isAlive());
            for (ServerPlayer sp : players) {
                Sm64Network.sendToPlayer(sp, new Sm64HealthPacket(-2, this.getX(), this.getY(), this.getZ()));
                sl.playSound(null, this.blockPosition(), ModSounds.GROUND_POUND_THUD.get(), SoundSource.HOSTILE, 0.95f, 0.65f);
                hitCooldown = 18;
                break;
            }
        }
    }

    private void tickMountainPath(ServerLevel sl) {
        if (respawnDelay > 0) {
            respawnDelay--;
            if (respawnDelay == 0) {
                waypointIdx = 0;
                segProgress = 0.0f;
                Vec3 p0 = Sm64Dimension.BOWLING_BALL_PATH0[0];
                this.setPos(p0.x, p0.y + 0.95, p0.z);
                this.xo = this.getX();
                this.yo = this.getY();
                this.zo = this.getZ();
            }
            return;
        }

        Vec3[] path = Sm64Dimension.BOWLING_BALL_PATH0;
        if (waypointIdx >= path.length - 1) {
            // Burst dramatically into smoke at the bottom of Bob-omb Mountain and respawn at the top chute!
            sl.sendParticles(ParticleTypes.EXPLOSION, this.getX(), this.getY() + 0.4, this.getZ(), 2, 0.3, 0.3, 0.3, 0.02);
            sl.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, this.getX(), this.getY() + 0.3, this.getZ(), 10, 0.4, 0.3, 0.4, 0.04);
            sl.playSound(null, this.blockPosition(), SoundEvents.GENERIC_EXPLODE, SoundSource.HOSTILE, 0.55f, 0.7f);
            respawnDelay = 28;
            return;
        }

        Vec3 a = path[waypointIdx];
        Vec3 b = path[waypointIdx + 1];
        double segLen = Math.max(0.5, a.distanceTo(b));
        double speedBlocksPerTick = 0.46; // Exact brisk N64 Bob-omb Mountain roll speed!
        segProgress += (float) (speedBlocksPerTick / segLen);
        while (segProgress >= 1.0f && waypointIdx < path.length - 1) {
            segProgress -= 1.0f;
            waypointIdx++;
            if (waypointIdx < path.length - 1) {
                a = path[waypointIdx];
                b = path[waypointIdx + 1];
            }
        }

        if (waypointIdx < path.length - 1) {
            Vec3 pos = a.lerp(b, Mth.clamp(segProgress, 0.0f, 1.0f));
            double bounce = Math.abs(Math.sin(this.tickCount * 0.45)) * 0.16;
            this.setPos(pos.x, pos.y + 0.92 + bounce, pos.z);
            if (this.tickCount % 3 == 0) {
                sl.sendParticles(ParticleTypes.SMOKE, pos.x, pos.y + 0.15, pos.z, 1, 0.15, 0.05, 0.15, 0.01);
            }
        }
    }

    private void tickPitPatrol(ServerLevel sl) {
        if (homeAnchor == null) {
            homeAnchor = this.position();
        }
        int phase = this.entityData.get(DATA_PHASE);
        double ang = (this.tickCount + phase * 35) * 0.055;
        double rad = 2.45;
        double nx = homeAnchor.x + Math.cos(ang) * rad;
        double nz = homeAnchor.z + Math.sin(ang * 0.85) * rad;
        double bounce = Math.abs(Math.sin(this.tickCount * 0.32 + phase)) * 0.14;
        this.setPos(nx, homeAnchor.y + 0.92 + bounce, nz);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        this.entityData.set(DATA_MODE, tag.getInt("Mode"));
        this.entityData.set(DATA_PHASE, tag.getInt("Phase"));
        if (tag.contains("HomeX")) {
            this.homeAnchor = new Vec3(tag.getDouble("HomeX"), tag.getDouble("HomeY"), tag.getDouble("HomeZ"));
        }
        this.waypointIdx = tag.getInt("Waypoint");
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.putInt("Mode", getMode());
        tag.putInt("Phase", this.entityData.get(DATA_PHASE));
        if (homeAnchor != null) {
            tag.putDouble("HomeX", homeAnchor.x);
            tag.putDouble("HomeY", homeAnchor.y);
            tag.putDouble("HomeZ", homeAnchor.z);
        }
        tag.putInt("Waypoint", waypointIdx);
    }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }
}
