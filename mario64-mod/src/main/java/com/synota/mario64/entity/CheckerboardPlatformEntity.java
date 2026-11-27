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

    // Exact 1996 bob/script.c parameters: BPARAM2(40) -> travel = 40 * 10 = 400 SM64 units!
    private static final double TRAVEL_BLOCKS = 400.0 / Sm64Dimension.SM64_SCALE;
    private static final int MOVE_TICKS = 34;
    private static final int ROTATE_TICKS = 16;
    private static final int HALF_CYCLE = MOVE_TICKS + ROTATE_TICKS;
    private static final int FULL_CYCLE = HALF_CYCLE * 2;

    public float prevPitchDeg = 0.0f;

    public CheckerboardPlatformEntity(EntityType<? extends CheckerboardPlatformEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    public void configure(double baseY, int slot) {
        this.entityData.set(DATA_BASE_Y, (float) baseY);
        this.entityData.set(DATA_SLOT, slot);
    }

    public float getPitchDeg() {
        return this.entityData.get(DATA_PITCH_DEG);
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
        this.xo = this.getX();
        this.yo = this.getY();
        this.zo = this.getZ();
        this.prevPitchDeg = getPitchDeg();

        // Deterministic world-gameTime phase so both elevators stay 100% synced on client & server!
        long t = this.level().getGameTime();
        int slot = this.entityData.get(DATA_SLOT);
        int phase = (int) ((t + (slot == 1 ? HALF_CYCLE : 0)) % FULL_CYCLE);

        double baseY = this.entityData.get(DATA_BASE_Y);
        double yOffset;
        float pitch;

        if (phase < MOVE_TICKS) {
            // Moving UP
            float frac = phase / (float) MOVE_TICKS;
            yOffset = frac * TRAVEL_BLOCKS;
            pitch = 0.0f;
        } else if (phase < HALF_CYCLE) {
            // Rotating 180 deg at top!
            float frac = (phase - MOVE_TICKS) / (float) ROTATE_TICKS;
            yOffset = TRAVEL_BLOCKS;
            pitch = frac * 180.0f;
        } else if (phase < HALF_CYCLE + MOVE_TICKS) {
            // Moving DOWN
            float frac = (phase - HALF_CYCLE) / (float) MOVE_TICKS;
            yOffset = (1.0 - frac) * TRAVEL_BLOCKS;
            pitch = 180.0f;
        } else {
            // Rotating 180 deg at bottom!
            float frac = (phase - HALF_CYCLE - MOVE_TICKS) / (float) ROTATE_TICKS;
            yOffset = 0.0;
            pitch = 180.0f + frac * 180.0f;
        }

        double newY = baseY + yOffset;
        this.setPos(this.getX(), newY, this.getZ());
        if (!this.level().isClientSide) {
            this.entityData.set(DATA_PITCH_DEG, pitch);
        } else {
            final Vec3 colPos = new Vec3(this.getX(), newY, this.getZ());
            final float pDeg = pitch;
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
