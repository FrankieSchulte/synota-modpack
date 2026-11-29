package com.synota.mario64.entity;

import com.synota.mario64.client.sm64.Sm64DynamicCollision;
import com.synota.mario64.network.Sm64ParticlePacket;
import com.synota.mario64.registry.ModEntities;
import com.synota.mario64.registry.ModSounds;
import net.minecraft.nbt.CompoundTag;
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
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkHooks;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Authentic 1996 SM64 5-Coin Spin-Around & Ground-Poundable Wooden Post (bhvWoodenPost)!
 *  - Running a full 360-degree circle around the post pops 5 Yellow Coins in a celebratory spiral!
 *  - Ground-Pounding on top sinks the post down (3 hits -> pops a coin)!
 */
public class WoodenPostEntity extends Entity {
    private static final EntityDataAccessor<Integer> DATA_HITS =
            SynchedEntityData.defineId(WoodenPostEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> DATA_COINS_DISPENSED =
            SynchedEntityData.defineId(WoodenPostEntity.class, EntityDataSerializers.BOOLEAN);

    private final Map<UUID, Double> lastAngle = new HashMap<>();
    private final Map<UUID, Double> accumAngle = new HashMap<>();

    public WoodenPostEntity(EntityType<? extends WoodenPostEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    public int getHits() {
        return this.entityData.get(DATA_HITS);
    }

    public boolean isDispensed() {
        return this.entityData.get(DATA_COINS_DISPENSED);
    }

    public double getSinkOffset() {
        return getHits() * 0.62;
    }

    @Override
    protected void defineSynchedData() {
        this.entityData.define(DATA_HITS, 0);
        this.entityData.define(DATA_COINS_DISPENSED, false);
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide) {
            final String colKey = "wpost_" + this.getId();
            if (getHits() < 3) {
                DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () ->
                        Sm64DynamicCollision.updateActorCollision(
                                colKey, "poundable_pole",
                                this.position().add(0.0, -getSinkOffset(), 0.0),
                                0.0f, 0.0f, 0.0f, 1.0f, 1.0f, 1.0f
                        )
                );
            } else {
                DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> Sm64DynamicCollision.removeCollision(colKey));
            }
            return;
        }
        if (isDispensed() || getHits() >= 3 || !(this.level() instanceof ServerLevel sl)) {
            return;
        }

        // Authentic 1996 SM64 spin-around angle accumulation!
        AABB nearBox = new AABB(getX() - 3.6, getY() - 1.0, getZ() - 3.6, getX() + 3.6, getY() + 3.0, getZ() + 3.6);
        for (ServerPlayer sp : sl.getEntitiesOfClass(ServerPlayer.class, nearBox, p -> p.isAlive() && !p.isSpectator())) {
            double dx = sp.getX() - getX();
            double dz = sp.getZ() - getZ();
            double dist = Math.hypot(dx, dz);
            if (dist < 0.45 || dist > 3.2) {
                lastAngle.remove(sp.getUUID());
                accumAngle.remove(sp.getUUID());
                continue;
            }
            double ang = Math.atan2(dz, dx);
            Double prev = lastAngle.put(sp.getUUID(), ang);
            if (prev != null) {
                double delta = ang - prev;
                while (delta > Math.PI) delta -= Math.PI * 2.0;
                while (delta < -Math.PI) delta += Math.PI * 2.0;
                double total = accumAngle.getOrDefault(sp.getUUID(), 0.0) + delta;
                accumAngle.put(sp.getUUID(), total);
                if (Math.abs(total) >= Math.PI * 1.92) {
                    dispenseFiveCoins(sl);
                    break;
                }
            }
        }
    }

    private void dispenseFiveCoins(ServerLevel sl) {
        this.entityData.set(DATA_COINS_DISPENSED, true);
        sl.playSound(null, this.blockPosition(), ModSounds.STAR_DOOR_CHIME.get(), SoundSource.BLOCKS, 1.0f, 1.35f);
        Sm64ParticlePacket.send(sl, Sm64ParticlePacket.SPARKLE, getX(), getY() + 1.5, getZ(), 10, 0.7f, 1.0f, 0xFFE866);
        for (int i = 0; i < 5; i++) {
            double a = (Math.PI * 2.0 * i) / 5.0;
            CoinEntity coin = ModEntities.YELLOW_COIN.get().create(sl);
            if (coin != null) {
                coin.moveTo(getX() + Math.cos(a) * 0.7, getY() + 1.7, getZ() + Math.sin(a) * 0.7, 0, 0);
                coin.setDeltaMovement(Math.cos(a) * 0.16, 0.34, Math.sin(a) * 0.16);
                coin.enableDropPhysics();
                sl.addFreshEntity(coin);
            }
        }
    }

    public void onGroundPoundHit(ServerLevel sl) {
        int h = getHits();
        if (h >= 3) {
            return;
        }
        this.entityData.set(DATA_HITS, h + 1);
        sl.playSound(null, this.blockPosition(), ModSounds.GROUND_POUND_THUD.get(), SoundSource.BLOCKS, 0.9f, 1.15f);
        if (!isDispensed() && h + 1 >= 3) {
            dispenseFiveCoins(sl);
        }
    }

    @Override
    public void onClientRemoval() {
        super.onClientRemoval();
        final String colKey = "wpost_" + this.getId();
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> Sm64DynamicCollision.removeCollision(colKey));
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        this.entityData.set(DATA_HITS, tag.getInt("Hits"));
        this.entityData.set(DATA_COINS_DISPENSED, tag.getBoolean("Dispensed"));
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.putInt("Hits", getHits());
        tag.putBoolean("Dispensed", isDispensed());
    }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }
}
