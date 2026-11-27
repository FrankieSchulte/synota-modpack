package com.synota.mario64.entity;

import com.synota.mario64.dimension.Sm64Dimension;
import com.synota.mario64.dimension.Sm64SavedData;
import com.synota.mario64.dimension.Sm64Stars;
import com.synota.mario64.dimension.Sm64Warper;
import com.synota.mario64.network.Sm64HealthPacket;
import com.synota.mario64.network.Sm64Network;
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
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkHooks;

/**
 * Spinning 3D collectible Yellow Coin & Red Coin!
 * Collecting all 8 Red Coins in Bob-omb Battlefield spawns the Red Coin Power Star with classic ascending chimes!
 */
public class CoinEntity extends Entity {
    private static final EntityDataAccessor<Boolean> DATA_IS_RED =
            SynchedEntityData.defineId(CoinEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> DATA_RED_INDEX =
            SynchedEntityData.defineId(CoinEntity.class, EntityDataSerializers.INT);

    private boolean poppedWithPhysics = false;

    public CoinEntity(EntityType<? extends CoinEntity> type, Level level) {
        super(type, level);
        this.entityData.set(DATA_IS_RED, type == ModEntities.RED_COIN.get());
    }

    public boolean isRedCoin() {
        return this.entityData.get(DATA_IS_RED);
    }

    public void setRedCoinIndex(int idx) {
        this.entityData.set(DATA_IS_RED, true);
        this.entityData.set(DATA_RED_INDEX, idx);
    }

    public int getRedCoinIndex() {
        return this.entityData.get(DATA_RED_INDEX);
    }

    public void enableDropPhysics() {
        this.poppedWithPhysics = true;
    }

    @Override
    protected void defineSynchedData() {
        this.entityData.define(DATA_IS_RED, false);
        this.entityData.define(DATA_RED_INDEX, -1);
    }

    @Override
    public void tick() {
        super.tick();
        if (poppedWithPhysics) {
            Vec3 vel = this.getDeltaMovement();
            if (!this.onGround()) {
                vel = vel.add(0, -0.04, 0);
            } else {
                vel = new Vec3(vel.x * 0.72, 0.0, vel.z * 0.72);
                if (vel.lengthSqr() < 0.0005) {
                    poppedWithPhysics = false;
                    vel = Vec3.ZERO;
                }
            }
            this.setDeltaMovement(vel);
            this.move(MoverType.SELF, this.getDeltaMovement());
        }

        if (this.level().isClientSide) {
            if (isRedCoin() && this.tickCount % 8 == 0) {
                this.level().addParticle(
                        ParticleTypes.CRIMSON_SPORE,
                        this.getX() + (random.nextDouble() - 0.5) * 0.5,
                        this.getY() + 0.4,
                        this.getZ() + (random.nextDouble() - 0.5) * 0.5,
                        0, 0.02, 0
                );
            }
            return;
        }

        if (!(this.level() instanceof ServerLevel serverLevel)) {
            return;
        }

        for (ServerPlayer player : serverLevel.getEntitiesOfClass(ServerPlayer.class, this.getBoundingBox().inflate(0.75))) {
            collect(serverLevel, player);
            break;
        }
    }

    private void collect(ServerLevel level, ServerPlayer player) {
        Sm64SavedData data = Sm64SavedData.get(level);
        if (isRedCoin()) {
            data.addCoins(player.getUUID(), 2); // Red coins count as 2 coins in SM64!
            int idx = getRedCoinIndex();
            if (idx < 0) {
                idx = this.blockPosition().hashCode() & 0xFF;
            }
            data.collectRedCoin(player.getUUID(), idx);
            int redCount = data.getRedCoinCount(player.getUUID());
            // Classic ascending 1..8 musical pitch scale!
            float pitch = 0.76f + (Math.min(8, redCount) - 1) * 0.095f;
            level.playSound(null, this.blockPosition(), ModSounds.COIN_RED.get(), SoundSource.PLAYERS, 0.95f, pitch);
            level.sendParticles(ParticleTypes.FLAME, getX(), getY() + 0.4, getZ(), 10, 0.25, 0.25, 0.25, 0.04);

            player.heal(2.0f);
            Sm64Network.sendToPlayer(player, new Sm64HealthPacket(2, getX(), getY(), getZ()));
            player.displayClientMessage(
                    Component.literal("♦ RED COIN " + redCount + " / 8!").withStyle(ChatFormatting.RED, ChatFormatting.BOLD),
                    true
            );

            if (redCount >= 8 && !data.isRedCoinStarSpawned()) {
                data.setRedCoinStarSpawned(true);
                spawnRedCoinPowerStar(level);
                player.sendSystemMessage(
                        Component.literal("★ All 8 Red Coins collected! A Power Star appeared at the Central Pedestal!")
                                .withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD)
                );
            }
        } else {
            data.addCoins(player.getUUID(), 1);
            level.playSound(null, this.blockPosition(), ModSounds.COIN_YELLOW.get(), SoundSource.PLAYERS, 0.75f, 1.0f);
            level.sendParticles(ParticleTypes.WAX_ON, getX(), getY() + 0.4, getZ(), 6, 0.2, 0.2, 0.2, 0.03);
            player.heal(2.0f); // Classic SM64 coin restores 1 wedge (+256 HP at +64/frame!)
            Sm64Network.sendToPlayer(player, new Sm64HealthPacket(1, getX(), getY(), getZ()));
        }

        Sm64Warper.syncHudToPlayer(player, level);
        this.discard();
    }

    private static void spawnRedCoinPowerStar(ServerLevel level) {
        Vec3 pos = Sm64Dimension.RED_COIN_STAR_POS;
        PowerStarEntity star = ModEntities.POWER_STAR.get().create(level);
        if (star != null) {
            star.configure(Sm64Stars.EIGHT_RED_COINS);
            star.moveTo(pos.x, pos.y, pos.z, 0.0f, 0.0f);
            level.addFreshEntity(star);
            level.playSound(null, star.blockPosition(), ModSounds.STAR_SPAWN.get(), SoundSource.MASTER, 1.2f, 1.0f);
            level.sendParticles(ParticleTypes.TOTEM_OF_UNDYING, pos.x, pos.y + 0.5, pos.z, 40, 0.6, 0.6, 0.6, 0.16);
        }
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        this.entityData.set(DATA_IS_RED, tag.getBoolean("IsRed"));
        this.entityData.set(DATA_RED_INDEX, tag.contains("RedIndex") ? tag.getInt("RedIndex") : -1);
        this.poppedWithPhysics = tag.getBoolean("Popped");
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.putBoolean("IsRed", isRedCoin());
        tag.putInt("RedIndex", getRedCoinIndex());
        tag.putBoolean("Popped", poppedWithPhysics);
    }

    @Override
    public boolean isNoGravity() {
        return !poppedWithPhysics;
    }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }
}
