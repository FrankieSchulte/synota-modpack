package com.synota.mario64.entity;

import com.synota.mario64.dimension.Sm64Dimension;
import com.synota.mario64.dimension.Sm64SavedData;
import com.synota.mario64.dimension.Sm64Stars;
import com.synota.mario64.dimension.Sm64StructurePlacer;
import com.synota.mario64.dimension.Sm64Warper;
import com.synota.mario64.network.Sm64HealthPacket;
import com.synota.mario64.network.Sm64Network;
import com.synota.mario64.network.Sm64ParticlePacket;
import com.synota.mario64.registry.ModSounds;
import net.minecraft.ChatFormatting;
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
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.network.NetworkHooks;

import java.util.List;

/**
 * Authentic 1996 SM64 Floating Sky Coin Ring (Star #5: "Mario Wings to the Sky")!
 * 5 vertical coin rings hover along the exact 1996 Bob-omb Battlefield sky trajectory from
 * Floating Sky Island (3000,3600,1250) to (-1506,5517,1250). Flying through all 5 center coins
 * spawns Power Star #5 at (-6600, 1000, 1250)!
 */
public class SkyCoinRingEntity extends Entity {
    private static final EntityDataAccessor<Integer> DATA_RING_INDEX =
            SynchedEntityData.defineId(SkyCoinRingEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> DATA_COLLECTED =
            SynchedEntityData.defineId(SkyCoinRingEntity.class, EntityDataSerializers.BOOLEAN);

    public SkyCoinRingEntity(EntityType<? extends SkyCoinRingEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    public void setRingIndex(int idx) {
        this.entityData.set(DATA_RING_INDEX, idx);
    }

    public int getRingIndex() {
        return this.entityData.get(DATA_RING_INDEX);
    }

    public boolean isCollected() {
        return this.entityData.get(DATA_COLLECTED);
    }

    @Override
    protected void defineSynchedData() {
        this.entityData.define(DATA_RING_INDEX, 0);
        this.entityData.define(DATA_COLLECTED, false);
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide || isCollected() || !(this.level() instanceof ServerLevel sl)) {
            return;
        }

        AABB ringBox = new AABB(
                this.getX() - 2.35, this.getY() - 2.35, this.getZ() - 2.35,
                this.getX() + 2.35, this.getY() + 2.35, this.getZ() + 2.35
        );
        List<ServerPlayer> players = sl.getEntitiesOfClass(ServerPlayer.class, ringBox,
                p -> p.isAlive() && !p.isSpectator());
        if (players.isEmpty()) {
            return;
        }

        ServerPlayer collector = players.get(0);
        this.entityData.set(DATA_COLLECTED, true);

        Sm64SavedData data = Sm64SavedData.get(sl);
        data.addCoins(collector.getUUID(), 8, "bob");
        int ringCount = data.collectSkyRing("bob", getRingIndex());
        Sm64Network.sendToPlayer(collector, new Sm64HealthPacket(
                2, this.getX(), this.getY(), this.getZ(), Sm64HealthPacket.SOUND_COIN_RED));
        Sm64ParticlePacket.send(sl, Sm64ParticlePacket.SPARKLE, this.getX(), this.getY(), this.getZ(), 14, 1.5f, 1.15f, 0xFFE866);
        Sm64Warper.syncHudToPlayer(collector, sl);

        collector.displayClientMessage(
                Component.literal("★ Sky Coin Ring " + ringCount + " / 5!")
                        .withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD),
                true
        );

        if (ringCount >= 5 && !data.isWingsStarSpawned()) {
            data.setWingsStarSpawned(true);
            Sm64StructurePlacer.spawnPowerStar(sl, Sm64Stars.MARIO_WINGS_TO_SKY, Sm64Dimension.WINGS_SKY_STAR_POS);
            sl.playSound(null, collector.blockPosition(), ModSounds.STAR_SPAWN.get(), SoundSource.MASTER, 1.25f, 1.0f);
            for (ServerPlayer sp : sl.players()) {
                sp.sendSystemMessage(
                        Component.literal("★ All 5 Sky Coin Rings cleared! Star #5: Mario Wings to the Sky appeared in the meadow!")
                                .withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD)
                );
            }
        }
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        setRingIndex(tag.getInt("RingIndex"));
        this.entityData.set(DATA_COLLECTED, tag.getBoolean("Collected"));
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.putInt("RingIndex", getRingIndex());
        tag.putBoolean("Collected", isCollected());
    }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }
}
