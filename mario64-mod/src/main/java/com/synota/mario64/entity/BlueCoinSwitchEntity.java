package com.synota.mario64.entity;

import com.synota.mario64.dimension.Sm64Dimension;
import com.synota.mario64.registry.ModEntities;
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
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkHooks;

/**
 * Authentic 1996 SM64 Blue Coin Switch!
 * Ground-pounding (or stomping) this blue 'P'-block switch compresses it flat, plays the classic
 * ticking countdown timer (10s), and spawns 5 shimmering timed Blue Coins (+5 coins each)!
 */
public class BlueCoinSwitchEntity extends Entity {
    private static final EntityDataAccessor<Integer> DATA_ACTIVE_TICKS =
            SynchedEntityData.defineId(BlueCoinSwitchEntity.class, EntityDataSerializers.INT);

    private static final int DURATION_TICKS = 220; // 11 seconds

    public BlueCoinSwitchEntity(EntityType<? extends BlueCoinSwitchEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    @Override
    protected void defineSynchedData() {
        this.entityData.define(DATA_ACTIVE_TICKS, 0);
    }

    public int getActiveTicks() {
        return this.entityData.get(DATA_ACTIVE_TICKS);
    }

    public boolean isPressed() {
        return getActiveTicks() > 0;
    }

    @Override
    public InteractionResult interact(Player player, InteractionHand hand) {
        if (!this.level().isClientSide && player instanceof ServerPlayer sp && !isPressed()) {
            sp.displayClientMessage(
                    Component.literal("Tip: Ground-Pound (Jump + Sneak) the Blue Coin Switch to spawn 5 Blue Coins!")
                            .withStyle(ChatFormatting.AQUA),
                    true
            );
        }
        return InteractionResult.sidedSuccess(this.level().isClientSide);
    }

    public void activate(ServerLevel level, ServerPlayer player) {
        if (isPressed()) {
            return;
        }
        this.entityData.set(DATA_ACTIVE_TICKS, DURATION_TICKS);
        level.playSound(null, this.blockPosition(), ModSounds.GROUND_POUND_THUD.get(), SoundSource.BLOCKS, 1.0f, 1.4f);
        level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, getX(), getY() + 0.4, getZ(), 24, 0.55, 0.35, 0.55, 0.08);

        for (Vec3 spot : Sm64Dimension.BLUE_COIN_SPOTS) {
            CoinEntity blue = ModEntities.BLUE_COIN.get().create(level);
            if (blue != null) {
                blue.setTimedDespawn(DURATION_TICKS);
                blue.moveTo(spot.x, spot.y, spot.z, 0.0f, 0.0f);
                level.addFreshEntity(blue);
                level.sendParticles(ParticleTypes.END_ROD, spot.x, spot.y + 0.5, spot.z, 8, 0.25, 0.25, 0.25, 0.04);
            }
        }

        player.displayClientMessage(
                Component.literal("◆ BLUE COIN SWITCH! Collect the 5 Blue Coins before time runs out!")
                        .withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD),
                true
        );
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide) {
            return;
        }
        int rem = getActiveTicks();
        if (rem > 0) {
            rem--;
            this.entityData.set(DATA_ACTIVE_TICKS, rem);
            // Classic SM64 switch timer tick-tock speeding up during the final 3 seconds!
            int interval = rem < 60 ? 5 : 10;
            if (rem > 0 && rem % interval == 0) {
                float pitch = rem < 60 ? 1.55f : 1.15f;
                this.level().playSound(null, this.blockPosition(), SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.BLOCKS, 0.75f, pitch);
            }
        }
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        this.entityData.set(DATA_ACTIVE_TICKS, tag.getInt("ActiveTicks"));
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.putInt("ActiveTicks", getActiveTicks());
    }

    @Override
    public boolean isPickable() {
        return true;
    }

    @Override
    public boolean isNoGravity() {
        return true;
    }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }
}
