package com.synota.mario64.entity;

import com.synota.mario64.client.sm64.Sm64DynamicCollision;
import com.synota.mario64.dimension.Sm64Dimension;
import com.synota.mario64.network.Sm64ParticlePacket;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkHooks;

/**
 * Exact 1996 SM64 Chain Chomp Iron Gate (bhvChainChompGate at (1456, 768, 446), yaw 326 deg)!
 * Blocks Mario from reaching Star #2 via live N64 collision (chain_chomp_gate.sm64actor) until
 * Chain Chomp is freed and smashes straight through it during the Chain Chomp Freed cutscene!
 */
public class ChainChompGateEntity extends Entity {
    private static final EntityDataAccessor<Boolean> DATA_BROKEN =
            SynchedEntityData.defineId(ChainChompGateEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Float> DATA_YAW_DEG =
            SynchedEntityData.defineId(ChainChompGateEntity.class, EntityDataSerializers.FLOAT);

    private int brokenTicks = 0;

    public ChainChompGateEntity(EntityType<? extends ChainChompGateEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    public void setGateYaw(float yawDeg) {
        this.entityData.set(DATA_YAW_DEG, yawDeg);
        this.setYRot(yawDeg);
    }

    public float getGateYawDeg() {
        return this.entityData.get(DATA_YAW_DEG);
    }

    public boolean isBroken() {
        return this.entityData.get(DATA_BROKEN);
    }

    public int getBrokenTicks() {
        return brokenTicks;
    }

    /** Called by ChainChompEntity when it lunges into and blasts away the gate! */
    public void smash(ServerLevel level) {
        if (isBroken()) {
            return;
        }
        this.entityData.set(DATA_BROKEN, true);
        Sm64ParticlePacket.send(level, Sm64ParticlePacket.EXPLOSION, getX(), getY() + 2.2, getZ(), 10, 1.6f, 1.65f);
        Sm64ParticlePacket.send(level, Sm64ParticlePacket.WALK_SMOKE, getX(), getY() + 2.0, getZ(), 12, 2.0f, 1.4f);
    }

    @Override
    protected void defineSynchedData() {
        this.entityData.define(DATA_BROKEN, false);
        this.entityData.define(DATA_YAW_DEG, Sm64Dimension.CHAIN_CHOMP_GATE_YAW);
    }

    @Override
    public void tick() {
        super.tick();
        if (isBroken()) {
            brokenTicks++;
            if (this.level().isClientSide) {
                final String key = "chomp_gate_" + this.getId();
                DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> Sm64DynamicCollision.removeCollision(key));
            } else if (brokenTicks > 24) {
                this.discard();
            }
            return;
        }

        if (this.level().isClientSide) {
            final Vec3 colPos = this.position();
            final float yaw = getGateYawDeg();
            final String key = "chomp_gate_" + this.getId();
            DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () ->
                    Sm64DynamicCollision.updateActorCollision(key, "chain_chomp_gate", colPos, 0.0f, yaw, 0.0f, 1.0f, 1.0f, 1.0f));
        }
    }

    @Override
    public void onClientRemoval() {
        super.onClientRemoval();
        final String key = "chomp_gate_" + this.getId();
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> Sm64DynamicCollision.removeCollision(key));
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        this.entityData.set(DATA_BROKEN, tag.getBoolean("Broken"));
        if (tag.contains("YawDeg")) {
            setGateYaw(tag.getFloat("YawDeg"));
        }
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.putBoolean("Broken", isBroken());
        tag.putFloat("YawDeg", getGateYawDeg());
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
