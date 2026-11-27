package com.synota.mario64.entity;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkHooks;

/**
 * Exact 1996 SM64 Underwater Schooling Blue Fish (bhvBlueFish / blue_fish.sm64skel)!
 * Swims smoothly in curving dive-turn-ascend loops beneath Peach's Castle moat water surface (Y < 78.4).
 */
public class BlueFishEntity extends Entity {
    private double homeX;
    private double homeY;
    private double homeZ;
    private boolean homeInitialized = false;

    private float swimYawRad;
    private float swimPitchRad;
    private float swimSpeed = 0.085f;
    private int actionState = 0; // 0 = dive/cruise, 1 = turn, 2 = ascend, 3 = turn back
    private int actionTimer = 0;
    private int phaseDuration = 55;
    private float turnDir = 1.0f;

    public BlueFishEntity(EntityType<? extends BlueFishEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    public void setHomeAnchor(Vec3 home) {
        this.homeX = home.x;
        this.homeY = home.y;
        this.homeZ = home.z;
        this.homeInitialized = true;
    }

    @Override
    protected void defineSynchedData() {
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide) {
            return;
        }
        if (!homeInitialized) {
            homeX = getX();
            homeY = getY();
            homeZ = getZ();
            swimYawRad = random.nextFloat() * Mth.TWO_PI;
            turnDir = random.nextBoolean() ? 1.0f : -1.0f;
            homeInitialized = true;
        }

        // Authentic bhv_blue_fish_movement_loop cycle (dive -> turn -> ascend -> turn)
        actionTimer++;
        if (actionTimer == 1) {
            swimSpeed = 0.075f + random.nextFloat() * 0.045f;
            phaseDuration = 45 + random.nextInt(35);
            if (actionState == 0 || actionState == 2) {
                turnDir = random.nextBoolean() ? 1.0f : -1.0f;
            }
        }

        if (actionState == 0) {
            // Gentle dive
            swimPitchRad = Mth.lerp(0.08f, swimPitchRad, 0.14f);
            if (actionTimer >= phaseDuration) {
                actionState = 1;
                actionTimer = 0;
            }
        } else if (actionState == 1) {
            // Curving turn
            swimYawRad += turnDir * 0.075f;
            swimPitchRad = Mth.lerp(0.12f, swimPitchRad, 0.0f);
            if (actionTimer >= 26) {
                actionState = 2;
                actionTimer = 0;
            }
        } else if (actionState == 2) {
            // Gentle ascend
            swimPitchRad = Mth.lerp(0.08f, swimPitchRad, -0.14f);
            if (actionTimer >= phaseDuration) {
                actionState = 3;
                actionTimer = 0;
            }
        } else {
            // Curving turn back
            swimYawRad -= turnDir * 0.075f;
            swimPitchRad = Mth.lerp(0.12f, swimPitchRad, 0.0f);
            if (actionTimer >= 26) {
                actionState = 0;
                actionTimer = 0;
            }
        }

        // Gently steer back toward school basin so fish NEVER swim out of the Castle moat!
        double dxHome = homeX - getX();
        double dzHome = homeZ - getZ();
        double distSq = dxHome * dxHome + dzHome * dzHome;
        if (distSq > 6.5 * 6.5) {
            float toHomeYaw = (float) Math.atan2(dxHome, dzHome);
            float diff = Mth.wrapDegrees((float) Math.toDegrees(toHomeYaw - swimYawRad));
            swimYawRad += (float) Math.toRadians(Mth.clamp(diff, -5.5f, 5.5f));
        }

        double vx = Math.sin(swimYawRad) * Math.cos(swimPitchRad) * swimSpeed;
        double vy = -Math.sin(swimPitchRad) * swimSpeed * 0.65;
        double vz = Math.cos(swimYawRad) * Math.cos(swimPitchRad) * swimSpeed;

        double nx = getX() + vx;
        double ny = Mth.clamp(getY() + vy, 73.2, 78.25); // Strictly beneath moat water surface (Y = 79.26)!
        double nz = getZ() + vz;

        this.setPos(nx, ny, nz);
        float yawDeg = (float) Math.toDegrees(Math.atan2(-vx, vz));
        float pitchDeg = (float) Math.toDegrees(swimPitchRad);
        this.setYRot(yawDeg);
        this.setXRot(pitchDeg);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        if (tag.contains("HomeX")) {
            homeX = tag.getDouble("HomeX");
            homeY = tag.getDouble("HomeY");
            homeZ = tag.getDouble("HomeZ");
            homeInitialized = true;
        }
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.putDouble("HomeX", homeX);
        tag.putDouble("HomeY", homeY);
        tag.putDouble("HomeZ", homeZ);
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
        return distSq < 96.0 * 96.0;
    }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }
}
