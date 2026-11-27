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
 * Spinning 1996 SM64 Collectible Coins: Yellow (+1), Red (+2, 8 = Red Coin Star), and Timed Blue (+5)!
 * Reaching 100 coins in Bob-omb Battlefield immediately spawns the 100-Coin Power Star (which does NOT kick Mario out)!
 */
public class CoinEntity extends Entity {
    public static final int TYPE_YELLOW = 0;
    public static final int TYPE_RED = 1;
    public static final int TYPE_BLUE = 2;

    private static final EntityDataAccessor<Integer> DATA_COIN_TYPE =
            SynchedEntityData.defineId(CoinEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_RED_INDEX =
            SynchedEntityData.defineId(CoinEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_DESPAWN_TICKS =
            SynchedEntityData.defineId(CoinEntity.class, EntityDataSerializers.INT);

    private boolean poppedWithPhysics = false;

    public CoinEntity(EntityType<? extends CoinEntity> type, Level level) {
        super(type, level);
        if (type == ModEntities.RED_COIN.get()) {
            this.entityData.set(DATA_COIN_TYPE, TYPE_RED);
        } else if (type == ModEntities.BLUE_COIN.get()) {
            this.entityData.set(DATA_COIN_TYPE, TYPE_BLUE);
        } else {
            this.entityData.set(DATA_COIN_TYPE, TYPE_YELLOW);
        }
    }

    public int getCoinType() {
        return this.entityData.get(DATA_COIN_TYPE);
    }

    public boolean isRedCoin() {
        return getCoinType() == TYPE_RED;
    }

    public boolean isBlueCoin() {
        return getCoinType() == TYPE_BLUE;
    }

    public void setRedCoinIndex(int idx) {
        this.entityData.set(DATA_COIN_TYPE, TYPE_RED);
        this.entityData.set(DATA_RED_INDEX, idx);
    }

    public int getRedCoinIndex() {
        return this.entityData.get(DATA_RED_INDEX);
    }

    public void setTimedDespawn(int ticks) {
        this.entityData.set(DATA_DESPAWN_TICKS, ticks);
    }

    public int getDespawnTicks() {
        return this.entityData.get(DATA_DESPAWN_TICKS);
    }

    public void enableDropPhysics() {
        this.poppedWithPhysics = true;
    }

    @Override
    protected void defineSynchedData() {
        this.entityData.define(DATA_COIN_TYPE, TYPE_YELLOW);
        this.entityData.define(DATA_RED_INDEX, -1);
        this.entityData.define(DATA_DESPAWN_TICKS, -1);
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

        int despawn = getDespawnTicks();
        if (despawn > 0) {
            if (!this.level().isClientSide) {
                despawn--;
                this.entityData.set(DATA_DESPAWN_TICKS, despawn);
                if (despawn <= 0) {
                    this.discard();
                    return;
                }
            }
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
            } else if (isBlueCoin() && this.tickCount % 6 == 0) {
                this.level().addParticle(
                        ParticleTypes.SOUL_FIRE_FLAME,
                        this.getX() + (random.nextDouble() - 0.5) * 0.45,
                        this.getY() + 0.45,
                        this.getZ() + (random.nextDouble() - 0.5) * 0.45,
                        0, 0.025, 0
                );
            }
            return;
        }

        if (!(this.level() instanceof ServerLevel serverLevel)) {
            return;
        }

        for (ServerPlayer player : serverLevel.getEntitiesOfClass(ServerPlayer.class, this.getBoundingBox().inflate(0.85))) {
            collect(serverLevel, player);
            break;
        }
    }

    private void collect(ServerLevel level, ServerPlayer player) {
        Sm64SavedData data = Sm64SavedData.get(level);
        int newCoins;
        if (isRedCoin()) {
            newCoins = data.addCoins(player.getUUID(), 2);
            int idx = getRedCoinIndex();
            if (idx < 0) {
                idx = this.blockPosition().hashCode() & 0xFF;
            }
            data.collectRedCoin(player.getUUID(), idx);
            int redCount = data.getRedCoinCount(player.getUUID());
            float pitch = 0.76f + (Math.min(8, redCount) - 1) * 0.095f;
            level.playSound(null, this.blockPosition(), ModSounds.COIN_RED.get(), SoundSource.PLAYERS, 0.95f, pitch);
            level.sendParticles(ParticleTypes.FLAME, getX(), getY() + 0.4, getZ(), 10, 0.25, 0.25, 0.25, 0.04);

            player.heal(4.0f);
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
        } else if (isBlueCoin()) {
            newCoins = data.addCoins(player.getUUID(), 5); // Blue Coins = 5 coins + 2 health wedges!
            level.playSound(null, this.blockPosition(), ModSounds.COIN_RED.get(), SoundSource.PLAYERS, 1.0f, 1.42f);
            level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, getX(), getY() + 0.45, getZ(), 14, 0.3, 0.3, 0.3, 0.05);
            player.heal(4.0f);
            Sm64Network.sendToPlayer(player, new Sm64HealthPacket(2, getX(), getY(), getZ()));
            player.displayClientMessage(
                    Component.literal("◆ BLUE COIN! (+5 Coins)").withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD),
                    true
            );
        } else {
            newCoins = data.addCoins(player.getUUID(), 1);
            level.playSound(null, this.blockPosition(), ModSounds.COIN_YELLOW.get(), SoundSource.PLAYERS, 0.75f, 1.0f);
            level.sendParticles(ParticleTypes.WAX_ON, getX(), getY() + 0.4, getZ(), 6, 0.2, 0.2, 0.2, 0.03);
            player.heal(2.0f);
            Sm64Network.sendToPlayer(player, new Sm64HealthPacket(1, getX(), getY(), getZ()));
        }

        // Authentic 1996 SM64 100-Coin Power Star (spawns above Mario and does NOT exit the course!)
        if (newCoins >= 100
                && Sm64Dimension.detectZone(player.getZ()) == Sm64Dimension.Zone.BOBOMB
                && !data.isHundredCoinStarSpawned()) {
            data.setHundredCoinStarSpawned(true);
            PowerStarEntity star = ModEntities.POWER_STAR.get().create(level);
            if (star != null) {
                star.configure(Sm64Stars.ONE_HUNDRED_COINS);
                star.moveTo(player.getX(), player.getY() + 1.9, player.getZ(), 0.0f, 0.0f);
                level.addFreshEntity(star);
                level.playSound(null, star.blockPosition(), ModSounds.STAR_SPAWN.get(), SoundSource.MASTER, 1.25f, 1.0f);
                level.sendParticles(ParticleTypes.TOTEM_OF_UNDYING, star.getX(), star.getY(), star.getZ(), 36, 0.5, 0.5, 0.5, 0.16);
                player.sendSystemMessage(
                        Component.literal("★ 100 COINS! A 100-Coin Power Star appeared above you! (Grabbing it won't kick you out of the course!)")
                                .withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD)
                );
            }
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
        if (tag.contains("CoinType")) {
            this.entityData.set(DATA_COIN_TYPE, tag.getInt("CoinType"));
        } else {
            this.entityData.set(DATA_COIN_TYPE, tag.getBoolean("IsRed") ? TYPE_RED : TYPE_YELLOW);
        }
        this.entityData.set(DATA_RED_INDEX, tag.contains("RedIndex") ? tag.getInt("RedIndex") : -1);
        this.entityData.set(DATA_DESPAWN_TICKS, tag.contains("Despawn") ? tag.getInt("Despawn") : -1);
        this.poppedWithPhysics = tag.getBoolean("Popped");
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.putInt("CoinType", getCoinType());
        tag.putInt("RedIndex", getRedCoinIndex());
        tag.putInt("Despawn", getDespawnTicks());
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
