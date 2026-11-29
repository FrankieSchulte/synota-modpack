package com.synota.mario64.entity;

import com.synota.mario64.client.sm64.Sm64DynamicCollision;
import com.synota.mario64.compat.Retro64Bridge;
import com.synota.mario64.dimension.Sm64Dimension;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkHooks;

import java.util.List;

/**
 * Exact 1996 SM64 Course 1 Tilting Seesaw Platform (bhvSeesawPlatform at (-2303, 717, 1024), yaw 45 deg)!
 * Replicates bhv_seesaw_platform_update physics from sm64-master/src/game/behaviors/seesaw_platform.inc.c
 * and drives live tilting N64 collision (seesaw_platform.sm64actor / bob_seg7_collision_bridge)!
 */
public class SeesawPlatformEntity extends Entity {
    private static final EntityDataAccessor<Float> DATA_PITCH_DEG =
            SynchedEntityData.defineId(SeesawPlatformEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_YAW_DEG =
            SynchedEntityData.defineId(SeesawPlatformEntity.class, EntityDataSerializers.FLOAT);

    // Exact 1996 seesaw_platform.inc.c constants: max angular speed = 50 s16/30Hz = 0.412 deg/20Hz tick!
    private static final float MAX_TILT_DEG = 20.0f;
    private static final float MAX_PITCH_VEL_DEG = 0.41f;

    private float pitchVelDeg = 0.0f;
    public float prevPitchDeg = 0.0f;
    private int creakSoundCooldown = 0;

    public SeesawPlatformEntity(EntityType<? extends SeesawPlatformEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    public void setPlatformYaw(float yawDeg) {
        this.entityData.set(DATA_YAW_DEG, yawDeg);
        this.setYRot(yawDeg);
    }

    public float getPitchDeg() {
        return this.entityData.get(DATA_PITCH_DEG);
    }

    public float getSmoothedPitchDeg(float partialTick) {
        return Mth.lerp(partialTick, this.prevPitchDeg, getPitchDeg());
    }

    public float getPlatformYawDeg() {
        return this.entityData.get(DATA_YAW_DEG);
    }

    @Override
    protected void defineSynchedData() {
        this.entityData.define(DATA_PITCH_DEG, 0.0f);
        this.entityData.define(DATA_YAW_DEG, Sm64Dimension.SEESAW_PLATFORM_YAW);
    }

    @Override
    public void tick() {
        super.tick();
        this.prevPitchDeg = getPitchDeg();

        if (!this.level().isClientSide) {
            float pitch = getPitchDeg();
            float yawRad = (float) Math.toRadians(getPlatformYawDeg());
            float sinY = Mth.sin(yawRad);
            float cosY = Mth.cos(yawRad);

            // Find all players standing on the 16.4-block seesaw bridge and accumulate torque!
            List<Player> nearby = this.level().getEntitiesOfClass(Player.class, this.getBoundingBox().inflate(9.5, 4.5, 9.5));
            boolean occupied = false;
            float torqueSum = 0.0f;

            for (Player p : nearby) {
                if (p.isSpectator()) continue;
                double dx = p.getX() - this.getX();
                double dz = p.getZ() - this.getZ();
                // Project onto local seesaw axes (local +Z is along bridge length, local +X is bridge width)
                double localX = dx * cosY - dz * sinY;
                double localZ = dx * sinY + dz * cosY;
                if (Math.abs(localX) <= 2.25 && Math.abs(localZ) <= 8.4) {
                    // Expected deck height at localZ for current pitch
                    double deckY = this.getY() + 0.45 - localZ * Math.sin(Math.toRadians(pitch));
                    if (Math.abs(p.getY() - deckY) <= 1.85) {
                        occupied = true;
                        // Positive localZ tips front end down -> positive X rotation (+pitch)!
                        torqueSum += (float) localZ;
                    }
                }
            }

            if (occupied) {
                // Exact 1996 seesaw_platform.inc.c gentle torque:
                // 0.02 * 110 * (360/65536) * 1.5 = 0.018 deg/tick accel; 2x faster (0.036) when reversing!
                float accel = (pitchVelDeg * torqueSum < 0.0f) ? 0.036f : 0.018f;
                pitchVelDeg += torqueSum * accel;
                pitchVelDeg = Mth.clamp(pitchVelDeg, -MAX_PITCH_VEL_DEG, MAX_PITCH_VEL_DEG);
            } else {
                // Gently oscillate back toward level (0 deg) matching oscillate_toward(..., 3.0, 3.0)!
                float restore = -pitch * 0.008f;
                pitchVelDeg = (pitchVelDeg + restore) * 0.93f;
                pitchVelDeg = Mth.clamp(pitchVelDeg, -MAX_PITCH_VEL_DEG, MAX_PITCH_VEL_DEG);
                if (Math.abs(pitch) < 0.12f && Math.abs(pitchVelDeg) < 0.02f) {
                    pitch = 0.0f;
                    pitchVelDeg = 0.0f;
                }
            }

            pitch += pitchVelDeg;
            if (pitch > MAX_TILT_DEG) {
                pitch = MAX_TILT_DEG;
                if (pitchVelDeg > 0.0f) pitchVelDeg = 0.0f;
            } else if (pitch < -MAX_TILT_DEG) {
                pitch = -MAX_TILT_DEG;
                if (pitchVelDeg < 0.0f) pitchVelDeg = 0.0f;
            }

            this.entityData.set(DATA_PITCH_DEG, pitch);
        } else {
            float pitch = getPitchDeg();
            float yaw = getPlatformYawDeg();
            if (creakSoundCooldown > 0) {
                creakSoundCooldown--;
            } else if (Math.abs(pitch - prevPitchDeg) > 0.10f) {
                creakSoundCooldown = 16;
                DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> Retro64Bridge.playRomSound("SOUND_ENV_BOAT_ROCKING1"));
            }
            final Vec3 colPos = this.position();
            final String key = "seesaw_" + this.getId();
            DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () ->
                    Sm64DynamicCollision.updateActorCollision(key, "seesaw_platform", colPos, pitch, yaw, 0.0f, 1.0f, 1.0f, 1.0f));
        }
    }

    @Override
    public void onClientRemoval() {
        super.onClientRemoval();
        final String key = "seesaw_" + this.getId();
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> Sm64DynamicCollision.removeCollision(key));
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        if (tag.contains("YawDeg")) {
            setPlatformYaw(tag.getFloat("YawDeg"));
        }
        this.entityData.set(DATA_PITCH_DEG, tag.getFloat("PitchDeg"));
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.putFloat("YawDeg", getPlatformYawDeg());
        tag.putFloat("PitchDeg", getPitchDeg());
    }

    @Override
    public boolean isNoGravity() {
        return true;
    }

    @Override
    public boolean isPickable() {
        return false;
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distSq) {
        return distSq < 128.0 * 128.0;
    }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }
}
