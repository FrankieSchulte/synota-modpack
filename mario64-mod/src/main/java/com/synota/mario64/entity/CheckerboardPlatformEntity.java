package com.synota.mario64.entity;

import com.synota.mario64.client.sm64.Sm64DynamicCollision;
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
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkHooks;

/**
 * Exact 1996 SM64 Course 1 Checkerboard Elevator (bhvCheckerboardElevatorGroup / bhvCheckerboardPlatformSub)!
 * Spawns as an alternating pair at (1612, 300, 4611) with vertical travel = 400 SM64 units (~3.64 blocks),
 * scale (0.7, 1.5, 0.7), flipping cleanly at top & bottom and driving live moving N64 collision!
 */
public class CheckerboardPlatformEntity extends Entity {
    private static final EntityDataAccessor<Float> DATA_BASE_Y =
            SynchedEntityData.defineId(CheckerboardPlatformEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> DATA_SLOT =
            SynchedEntityData.defineId(CheckerboardPlatformEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> DATA_PITCH_DEG =
            SynchedEntityData.defineId(CheckerboardPlatformEntity.class, EntityDataSerializers.FLOAT);

    // Exact 1996 checkerboard_platform.inc.c conveyor loop:
    // BPARAM2(40) -> travel = 400 SM64 (3.636 blks), roller radius = 145 SM64 (1.318 blks),
    // 44 MC ticks vertical move + 42 MC ticks smooth full 180-deg flip over each roller!
    private static final double TRAVEL_BLOCKS = 400.0 / Sm64Dimension.SM64_SCALE;
    private static final double ROLLER_RADIUS = 145.0 / Sm64Dimension.SM64_SCALE;
    private static final double MOVE_TICKS = 44.0;
    private static final double ROTATE_TICKS = 42.0;
    private static final double HALF_CYCLE = MOVE_TICKS + ROTATE_TICKS;
    private static final double FULL_CYCLE = HALF_CYCLE * 2.0;

    public CheckerboardPlatformEntity(EntityType<? extends CheckerboardPlatformEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    public void configure(double baseY, int slot) {
        this.entityData.set(DATA_BASE_Y, (float) baseY);
        this.entityData.set(DATA_SLOT, slot);
    }

    public int getSlot() {
        return this.entityData.get(DATA_SLOT);
    }

    private double getContinuousPhase(float partialTick) {
        double raw = (this.level().getGameTime() + (double) partialTick)
                + (getSlot() == 1 ? HALF_CYCLE : 0.0);
        double mod = raw % FULL_CYCLE;
        return mod < 0.0 ? mod + FULL_CYCLE : mod;
    }

    /** Exact smooth local offset from the group anchor (this.position()) at sub-frame partialTick! */
    public Vec3 computeLocalOffset(float partialTick) {
        double phase = getContinuousPhase(partialTick);
        double yOff;
        double zOff;
        if (phase < MOVE_TICKS) {
            // Rising along -Z side
            double f = phase / MOVE_TICKS;
            zOff = -ROLLER_RADIUS;
            yOff = f * TRAVEL_BLOCKS;
        } else if (phase < HALF_CYCLE) {
            // Smooth full 180-deg semicircular flip over the top roller (-Z -> +Z)
            double f = (phase - MOVE_TICKS) / ROTATE_TICKS;
            double ang = f * Math.PI;
            zOff = -ROLLER_RADIUS * Math.cos(ang);
            yOff = TRAVEL_BLOCKS + ROLLER_RADIUS * Math.sin(ang);
        } else if (phase < HALF_CYCLE + MOVE_TICKS) {
            // Descending along +Z side
            double f = (phase - HALF_CYCLE) / MOVE_TICKS;
            zOff = ROLLER_RADIUS;
            yOff = (1.0 - f) * TRAVEL_BLOCKS;
        } else {
            // Smooth full 180-deg semicircular flip under the bottom roller (+Z -> -Z)
            double f = (phase - HALF_CYCLE - MOVE_TICKS) / ROTATE_TICKS;
            double ang = Math.PI + f * Math.PI;
            zOff = -ROLLER_RADIUS * Math.cos(ang);
            yOff = ROLLER_RADIUS * Math.sin(ang);
        }
        return new Vec3(0.0, yOff, zOff);
    }

    /** Exact world position of this platform deck at sub-frame partialTick (zero server teleport jitter!). */
    public Vec3 computeWorldPos(float partialTick) {
        double baseY = this.entityData.get(DATA_BASE_Y);
        Vec3 off = computeLocalOffset(partialTick);
        return new Vec3(this.getX(), baseY + off.y, this.getZ() + off.z);
    }

    /** Exact continuous pitch angle [0..360) with ZERO 359->0 wraparound snapback! */
    public float computePitchDeg(float partialTick) {
        double phase = getContinuousPhase(partialTick);
        if (phase < MOVE_TICKS) {
            return 0.0f;
        } else if (phase < HALF_CYCLE) {
            double f = (phase - MOVE_TICKS) / ROTATE_TICKS;
            return (float) (f * 180.0);
        } else if (phase < HALF_CYCLE + MOVE_TICKS) {
            return 180.0f;
        } else {
            double f = (phase - HALF_CYCLE - MOVE_TICKS) / ROTATE_TICKS;
            return (float) (180.0 + f * 180.0);
        }
    }

    @Override
    protected void defineSynchedData() {
        this.entityData.define(DATA_BASE_Y, (float) Sm64Dimension.CHECKERBOARD_GROUP_POS.y);
        this.entityData.define(DATA_SLOT, 0);
        this.entityData.define(DATA_PITCH_DEG, 0.0f);
    }

    @Override
    public void tick() {
        super.tick();
        // Keep MC entity fixed at the group anchor so MC never sends conflicting entity-move packets!
        if (this.level().isClientSide) {
            final Vec3 colPos = computeWorldPos(0.0f);
            final float pDeg = computePitchDeg(0.0f);
            final String key = "checker_" + this.getId();
            DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () ->
                    Sm64DynamicCollision.updateActorCollision(key, "checkerboard_platform", colPos, pDeg, 0.0f, 0.0f, 0.7f, 1.5f, 0.7f));
        }
    }

    @Override
    public void onClientRemoval() {
        super.onClientRemoval();
        final String key = "checker_" + this.getId();
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> Sm64DynamicCollision.removeCollision(key));
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        if (tag.contains("BaseY")) {
            this.entityData.set(DATA_BASE_Y, tag.getFloat("BaseY"));
        }
        this.entityData.set(DATA_SLOT, tag.getInt("Slot"));
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.putFloat("BaseY", this.entityData.get(DATA_BASE_Y));
        tag.putInt("Slot", this.entityData.get(DATA_SLOT));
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
