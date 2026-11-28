package com.synota.mario64.entity;

import com.synota.mario64.dimension.Sm64ServerCollision;
import com.synota.mario64.network.Sm64HealthPacket;
import com.synota.mario64.network.Sm64Network;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkHooks;

/**
 * Authentic 1996 SM64 Falling Water Bomb Spawner/Hazard (bhvWaterBombSpawner / water_bomb.sm64actor)!
 * Periodically drops translucent green-blue water bombs over the Course 1 bridge & mountain ridges
 * whenever a player approaches, splashing harmlessly on impact and dealing 1 SM64 wedge on direct hit!
 */
public class WaterBombEntity extends Entity {
    private static final EntityDataAccessor<Boolean> DATA_ACTIVE =
            SynchedEntityData.defineId(WaterBombEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Float> DATA_FLOOR_Y =
            SynchedEntityData.defineId(WaterBombEntity.class, EntityDataSerializers.FLOAT);

    private Vec3 spawnerAnchor = null;
    private double dropVy = 0.0;
    private int cooldownTicks = 40;

    public WaterBombEntity(EntityType<? extends WaterBombEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    public void configureSpawner(Vec3 anchor, int initialDelay) {
        this.spawnerAnchor = anchor;
        this.cooldownTicks = initialDelay;
        this.setPos(anchor.x, anchor.y, anchor.z);
    }

    public boolean isFalling() {
        return this.entityData.get(DATA_ACTIVE);
    }

    public float getTargetFloorY() {
        return this.entityData.get(DATA_FLOOR_Y);
    }

    @Override
    protected void defineSynchedData() {
        this.entityData.define(DATA_ACTIVE, false);
        this.entityData.define(DATA_FLOOR_Y, 80.0f);
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide || !(this.level() instanceof ServerLevel sl)) {
            return;
        }
        if (spawnerAnchor == null) {
            spawnerAnchor = this.position();
        }

        if (!isFalling()) {
            if (cooldownTicks > 0) {
                cooldownTicks--;
                return;
            }
            // Only drop when a player is within 24 blocks horizontally of the drop zone!
            ServerPlayer target = null;
            for (ServerPlayer sp : sl.players()) {
                if (sp.isAlive() && !sp.isSpectator()) {
                    double hDist = Math.hypot(sp.getX() - spawnerAnchor.x, sp.getZ() - spawnerAnchor.z);
                    if (hDist <= 24.0) {
                        target = sp;
                        break;
                    }
                }
            }
            if (target == null) {
                cooldownTicks = 20;
                return;
            }
            // Drop slightly randomized around the spawner/player bridge area
            double tx = spawnerAnchor.x + (sl.random.nextDouble() - 0.5) * 9.0;
            double tz = spawnerAnchor.z + (sl.random.nextDouble() - 0.5) * 9.0;
            double fy = Sm64ServerCollision.sampleFloorY(tx, target.getY() + 2.0, tz);
            if (Double.isNaN(fy)) {
                fy = target.getY();
            }
            double startY = fy + 16.0;
            this.setPos(tx, startY, tz);
            this.xo = tx;
            this.yo = startY;
            this.zo = tz;
            this.dropVy = -0.18;
            this.entityData.set(DATA_FLOOR_Y, (float) fy);
            this.entityData.set(DATA_ACTIVE, true);
            return;
        }

        // Actively falling toward target floor!
        dropVy = Math.max(-0.92, dropVy - 0.045);
        double ny = this.getY() + dropVy;
        float floorY = getTargetFloorY();
        if (ny <= floorY + 0.55) {
            // Splash / burst cleanly on impact!
            sl.sendParticles(ParticleTypes.SPLASH, getX(), floorY + 0.4, getZ(), 24, 0.9, 0.5, 0.9, 0.18);
            sl.sendParticles(ParticleTypes.BUBBLE_POP, getX(), floorY + 0.6, getZ(), 10, 0.6, 0.4, 0.6, 0.08);
            sl.playSound(null, this.blockPosition(), SoundEvents.GENERIC_SPLASH, SoundSource.HOSTILE, 0.75f, 0.85f);

            AABB blast = new AABB(getX() - 1.8, floorY - 0.5, getZ() - 1.8, getX() + 1.8, floorY + 2.2, getZ() + 1.8);
            for (ServerPlayer sp : sl.getEntitiesOfClass(ServerPlayer.class, blast, p -> p.isAlive() && !p.isCreative() && !p.isSpectator())) {
                Sm64Network.sendToPlayer(sp, new Sm64HealthPacket(-1, getX(), floorY, getZ()));
            }
            this.entityData.set(DATA_ACTIVE, false);
            this.cooldownTicks = 65 + sl.random.nextInt(45);
            this.setPos(spawnerAnchor.x, spawnerAnchor.y, spawnerAnchor.z);
        } else {
            this.setPos(this.getX(), ny, this.getZ());
        }
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        if (tag.contains("HomeX")) {
            this.spawnerAnchor = new Vec3(tag.getDouble("HomeX"), tag.getDouble("HomeY"), tag.getDouble("HomeZ"));
        }
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        if (spawnerAnchor != null) {
            tag.putDouble("HomeX", spawnerAnchor.x);
            tag.putDouble("HomeY", spawnerAnchor.y);
            tag.putDouble("HomeZ", spawnerAnchor.z);
        }
    }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }
}
