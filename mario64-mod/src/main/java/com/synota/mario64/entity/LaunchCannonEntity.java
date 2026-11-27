package com.synota.mario64.entity;

import com.synota.mario64.registry.ModSounds;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkHooks;

/**
 * Interactive SM64 Launch Cannon!
 * Right-click to hop inside, aim with your camera toward the Floating Sky Island,
 * and press JUMP (Space) or Right-Click again to BLAST OFF!
 */
public class LaunchCannonEntity extends Entity {
    private static final EntityDataAccessor<Float> DATA_AIM_YAW =
            SynchedEntityData.defineId(LaunchCannonEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_AIM_PITCH =
            SynchedEntityData.defineId(LaunchCannonEntity.class, EntityDataSerializers.FLOAT);

    public LaunchCannonEntity(EntityType<? extends LaunchCannonEntity> type, Level level) {
        super(type, level);
        this.blocksBuilding = true;
    }

    @Override
    protected void defineSynchedData() {
        // Default barrel aims invitingly up toward the Floating Sky Island (31, 90, 605)!
        this.entityData.define(DATA_AIM_YAW, -20.0f);
        this.entityData.define(DATA_AIM_PITCH, -42.0f);
    }

    public float getAimYaw() {
        return this.entityData.get(DATA_AIM_YAW);
    }

    public float getAimPitch() {
        return this.entityData.get(DATA_AIM_PITCH);
    }

    @Override
    public InteractionResult interact(Player player, InteractionHand hand) {
        if (this.level().isClientSide) {
            return InteractionResult.SUCCESS;
        }
        if (this.hasPassenger(player) && player instanceof ServerPlayer sp) {
            fireRider(sp);
            return InteractionResult.CONSUME;
        }
        if (this.getPassengers().isEmpty()) {
            player.startRiding(this, true);
            if (player instanceof ServerPlayer sp) {
                sp.displayClientMessage(
                        Component.literal("★ Aim at the Floating Sky Island! Press JUMP (Space) to FIRE!")
                                .withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD),
                        true
                );
            }
            return InteractionResult.CONSUME;
        }
        return InteractionResult.PASS;
    }

    public void fireRider(ServerPlayer player) {
        if (!this.hasPassenger(player)) {
            return;
        }
        Vec3 look = player.getLookAngle().normalize();
        player.stopRiding();

        // Calibrated for MC 1.20.1 player air drag (0.91 horiz, 0.98 vert) so aiming naturally
        // at the Floating Sky Island (+28.5 horiz, +25 Y) lands cleanly dead-center!
        double vx = look.x * 3.45;
        double vy = Math.max(0.95, look.y * 3.45 + 0.45);
        double vz = look.z * 3.45;
        player.teleportTo(this.getX() + look.x * 1.1, this.getY() + 1.55, this.getZ() + look.z * 1.1);
        player.setDeltaMovement(vx, vy, vz);
        player.hurtMarked = true;
        player.resetFallDistance();

        if (this.level() instanceof ServerLevel sl) {
            sl.playSound(null, this.blockPosition(), ModSounds.CANNON_FIRE.get(), SoundSource.BLOCKS, 1.3f, 1.0f);
            sl.sendParticles(ParticleTypes.EXPLOSION, getX() + look.x, getY() + 1.5, getZ() + look.z, 3, 0.3, 0.3, 0.3, 0.02);
            sl.sendParticles(ParticleTypes.LARGE_SMOKE, getX() + look.x, getY() + 1.5, getZ() + look.z, 24, 0.45, 0.45, 0.45, 0.14);
            sl.sendParticles(ParticleTypes.FLAME, getX() + look.x, getY() + 1.5, getZ() + look.z, 14, 0.3, 0.3, 0.3, 0.10);
        }
        player.displayClientMessage(Component.literal("★ BLAST OFF! ★").withStyle(ChatFormatting.YELLOW, ChatFormatting.BOLD), true);
    }

    @Override
    public void tick() {
        super.tick();
        if (!this.getPassengers().isEmpty() && this.getFirstPassenger() instanceof Player rider) {
            float yaw = rider.getYRot();
            float pitch = Mth.clamp(rider.getXRot(), -78.0f, -8.0f);
            this.entityData.set(DATA_AIM_YAW, yaw);
            this.entityData.set(DATA_AIM_PITCH, pitch);
            if (!this.level().isClientSide && this.tickCount % 35 == 0 && rider instanceof ServerPlayer sp) {
                sp.displayClientMessage(
                        Component.literal("Aim with mouse • Press JUMP (Space) to FIRE! • Sneak to exit")
                                .withStyle(ChatFormatting.YELLOW),
                        true
                );
            }
        }
    }

    @Override
    public double getPassengersRidingOffset() {
        return 0.72;
    }

    @Override
    public boolean isPickable() {
        return true;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        if (tag.contains("AimYaw")) {
            this.entityData.set(DATA_AIM_YAW, tag.getFloat("AimYaw"));
        }
        if (tag.contains("AimPitch")) {
            this.entityData.set(DATA_AIM_PITCH, tag.getFloat("AimPitch"));
        }
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.putFloat("AimYaw", getAimYaw());
        tag.putFloat("AimPitch", getAimPitch());
    }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }
}
