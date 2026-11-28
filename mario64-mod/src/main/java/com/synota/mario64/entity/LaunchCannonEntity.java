package com.synota.mario64.entity;

import com.synota.mario64.client.sm64.Sm64DynamicCollision;
import com.synota.mario64.dimension.Sm64SavedData;
import com.synota.mario64.dimension.Sm64StageRegistry;
import com.synota.mario64.network.Sm64Network;
import com.synota.mario64.network.Sm64TransitionPacket;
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
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkHooks;

/**
 * Interactive SM64 Launch Cannon!
 * Starts sealed with a 3D Cannon Hatch Lid (cannon_lid.sm64actor) until a player talks to the Pink
 * Cannon Bob-omb Buddy (DIALOG_004), then opens up so Mario can hop inside, aim in 1st-person barrel
 * view, and BLAST OFF with authentic ACT_SHOT_FROM_CANNON!
 */
public class LaunchCannonEntity extends Entity {
    private static final EntityDataAccessor<Float> DATA_AIM_YAW =
            SynchedEntityData.defineId(LaunchCannonEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_AIM_PITCH =
            SynchedEntityData.defineId(LaunchCannonEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Boolean> DATA_OPEN =
            SynchedEntityData.defineId(LaunchCannonEntity.class, EntityDataSerializers.BOOLEAN);

    public LaunchCannonEntity(EntityType<? extends LaunchCannonEntity> type, Level level) {
        super(type, level);
        this.blocksBuilding = true;
    }

    @Override
    protected void defineSynchedData() {
        this.entityData.define(DATA_AIM_YAW, 178.0f);
        this.entityData.define(DATA_AIM_PITCH, -38.0f);
        this.entityData.define(DATA_OPEN, false);
    }

    public boolean isOpen() {
        return this.entityData.get(DATA_OPEN);
    }

    public void setOpen(boolean open) {
        this.entityData.set(DATA_OPEN, open);
    }

    public void setDefaultAim(float yaw, float pitch) {
        this.entityData.set(DATA_AIM_YAW, yaw);
        this.entityData.set(DATA_AIM_PITCH, pitch);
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
        if (!isOpen()) {
            if (player instanceof ServerPlayer sp) {
                sp.displayClientMessage(
                        Component.literal("This cannon is sealed! Talk to the Pink Bob-omb Buddy near the meadow to open the cannons!")
                                .withStyle(ChatFormatting.YELLOW),
                        true
                );
            }
            return InteractionResult.CONSUME;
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

        // Calibrated for 1:1 Bob-omb Battlefield hill cannon -> Floating Sky Island (delta ~31 horiz, +17 Y)!
        double vx = look.x * 3.25;
        double vy = Math.max(0.95, look.y * 3.25 + 0.42);
        double vz = look.z * 3.25;
        player.teleportTo(this.getX() + look.x * 1.1, this.getY() + 1.55, this.getZ() + look.z * 1.1);
        player.setDeltaMovement(vx, vy, vz);
        player.hurtMarked = true;
        player.resetFallDistance();
        Sm64Network.sendToPlayer(player, new Sm64TransitionPacket(Sm64TransitionPacket.CANNON_LAUNCH, "", true, vx, vy, vz));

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
        if (!this.level().isClientSide && this.level() instanceof ServerLevel sl) {
            if (this.tickCount == 1 || this.tickCount % 10 == 0) {
                String courseId = Sm64StageRegistry.detectStage(this.position()).id();
                boolean unlocked = Sm64SavedData.get(sl).areCourseCannonsUnlocked(courseId);
                if (unlocked != isOpen()) {
                    setOpen(unlocked);
                }
            }
        } else if (this.level().isClientSide) {
            final String lidKey = "cannonlid_" + this.getId();
            if (!isOpen()) {
                final Vec3 lidPos = this.position().add(0.0, 0.32, 0.0);
                DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () ->
                        Sm64DynamicCollision.updateActorCollision(
                                lidKey, "cannon_lid", lidPos,
                                0.0f, 0.0f, 0.0f,
                                1.0f, 1.0f, 1.0f
                        ));
            } else {
                DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> Sm64DynamicCollision.removeCollision(lidKey));
            }
        }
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
    public void onClientRemoval() {
        super.onClientRemoval();
        final String lidKey = "cannonlid_" + this.getId();
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> Sm64DynamicCollision.removeCollision(lidKey));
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
        if (tag.contains("Open")) {
            setOpen(tag.getBoolean("Open"));
        }
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.putFloat("AimYaw", getAimYaw());
        tag.putFloat("AimPitch", getAimPitch());
        tag.putBoolean("Open", isOpen());
    }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }
}
