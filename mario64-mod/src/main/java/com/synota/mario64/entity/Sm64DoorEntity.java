package com.synota.mario64.entity;

import com.synota.mario64.client.sm64.Sm64DynamicCollision;
import com.synota.mario64.dimension.Sm64Dimension;
import com.synota.mario64.dimension.Sm64SavedData;
import com.synota.mario64.dimension.Sm64Warper;
import com.synota.mario64.network.Sm64DoorPacket;
import com.synota.mario64.network.Sm64Network;
import com.synota.mario64.network.Sm64TransitionPacket;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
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

import java.util.List;
import java.util.UUID;

/**
 * Exact 1996 SM64 Interactive Castle Doors & Star Doors (bhvDoor / bhvDoorWarp / bhvStarDoor)!
 *  - Renders exact compiled N64 door actors (castle_door, castle_door_0_star, castle_door_1_star,
 *    castle_door_3_star, key_door, wooden_door, star_door) at their exact castle_grounds & castle_inside coordinates!
 *  - Registers live blocking N64 collision when closed/locked and clears collision while swinging/sliding open!
 *  - Enforces server Star requirements (with authentic SM64 "It takes the power of N Stars..." rejection dialog
 *    and permanent Star Door unlock burst animation!)
 *  - Synchronizes paired double doors & transitions cleanly between Courtyard <-> Grand Lobby!
 */
public class Sm64DoorEntity extends Entity {
    private static final EntityDataAccessor<String> DATA_MODEL =
            SynchedEntityData.defineId(Sm64DoorEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<Float> DATA_BASE_YAW =
            SynchedEntityData.defineId(Sm64DoorEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> DATA_STARS_REQ =
            SynchedEntityData.defineId(Sm64DoorEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> DATA_DOUBLE =
            SynchedEntityData.defineId(Sm64DoorEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<String> DATA_WARP_TO =
            SynchedEntityData.defineId(Sm64DoorEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<Float> DATA_OPEN_PROGRESS =
            SynchedEntityData.defineId(Sm64DoorEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> DATA_SWING_SIGN =
            SynchedEntityData.defineId(Sm64DoorEntity.class, EntityDataSerializers.INT);

    private int openTimer = 0; // 0 = idle closed; > 0 = animating open -> hold -> close
    private int totalAnimTicks = 56;
    private int pendingWarpTick = -1;
    private UUID activeUserUuid = null;
    private int cooldownTicks = 0;

    public float prevOpenProgress = 0.0f;

    public Sm64DoorEntity(EntityType<? extends Sm64DoorEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    public void configure(String model, float yawDeg, int starsReq, boolean doubleDoor, String warpTo) {
        this.entityData.set(DATA_MODEL, model);
        this.entityData.set(DATA_BASE_YAW, yawDeg);
        this.entityData.set(DATA_STARS_REQ, starsReq);
        this.entityData.set(DATA_DOUBLE, doubleDoor);
        this.entityData.set(DATA_WARP_TO, warpTo == null ? "" : warpTo);
        this.setYRot(yawDeg);
    }

    public String getDoorModel() {
        return this.entityData.get(DATA_MODEL);
    }

    public float getBaseYawDeg() {
        return this.entityData.get(DATA_BASE_YAW);
    }

    public int getStarsRequired() {
        return this.entityData.get(DATA_STARS_REQ);
    }

    public boolean isDoubleDoor() {
        return this.entityData.get(DATA_DOUBLE);
    }

    public String getWarpTo() {
        return this.entityData.get(DATA_WARP_TO);
    }

    public float getOpenProgress() {
        return this.entityData.get(DATA_OPEN_PROGRESS);
    }

    public int getSwingSign() {
        return this.entityData.get(DATA_SWING_SIGN);
    }

    public boolean isStarSlidingDoor() {
        return "star_door".equals(getDoorModel());
    }

    /** Center of the door leaf in world space (exact 1996 SM64 door object position IS the leaf center!). */
    public Vec3 getDoorCenter() {
        return this.position().add(0.0, 1.15, 0.0);
    }

    /** Stable persistent ID for server-side Star Door unlock tracking. */
    public String getUnlockKey() {
        return getDoorModel() + "_" + Math.round(getX()) + "_" + Math.round(getY()) + "_" + Math.round(getZ());
    }

    @Override
    protected void defineSynchedData() {
        this.entityData.define(DATA_MODEL, "castle_door");
        this.entityData.define(DATA_BASE_YAW, 0.0f);
        this.entityData.define(DATA_STARS_REQ, 0);
        this.entityData.define(DATA_DOUBLE, false);
        this.entityData.define(DATA_WARP_TO, "");
        this.entityData.define(DATA_OPEN_PROGRESS, 0.0f);
        this.entityData.define(DATA_SWING_SIGN, 1);
    }

    @Override
    public InteractionResult interact(Player player, InteractionHand hand) {
        if (!this.level().isClientSide && player instanceof ServerPlayer sp) {
            tryOpenForPlayer(sp, true);
            return InteractionResult.SUCCESS;
        }
        return InteractionResult.CONSUME;
    }

    /**
     * Attempts to open this door for a player walking up to or clicking it!
     * Checks server Star count, plays Star Door unlock celebration on first unlock, syncs paired
     * double doors, and triggers the client SM64 door walk-through animation!
     */
    public void tryOpenForPlayer(ServerPlayer player, boolean explicitClick) {
        if (!(this.level() instanceof ServerLevel sl) || openTimer > 0 || cooldownTicks > 0) {
            return;
        }
        if (player.isSpectator() || player.isPassenger()) {
            return;
        }
        String warpTo = getWarpTo();
        if (!warpTo.isEmpty() && !Sm64Warper.canWarpNow(player)) {
            return;
        }

        Sm64SavedData data = Sm64SavedData.get(sl);
        int req = getStarsRequired();
        int have = data.getServerStars().size();
        String unlockKey = getUnlockKey();

        // 1. Star Gate Check!
        if (req > 0 && !data.isDoorUnlocked(unlockKey)) {
            if (have < req) {
                cooldownTicks = 35;
                Sm64Network.sendToPlayer(player, new Sm64DoorPacket(
                        Sm64DoorPacket.S2C_DOOR_LOCKED,
                        this.getId(), req, have, false, false,
                        getDoorCenter().x, getY(), getDoorCenter().z,
                        getBaseYawDeg(), 0, 0, 0
                ));
                return;
            }
            // First time unlocking this Star Door! Mark permanently unlocked (along with paired twin!)
            data.unlockDoor(unlockKey);
            Sm64DoorEntity twin = findPairedTwin(sl);
            if (twin != null) {
                data.unlockDoor(twin.getUnlockKey());
            }
            sl.sendParticles(ParticleTypes.TOTEM_OF_UNDYING, getDoorCenter().x, getY() + 1.4, getDoorCenter().z, 36, 0.7, 0.9, 0.7, 0.16);
            beginDoorSequence(sl, player, true);
            return;
        }

        beginDoorSequence(sl, player, false);
    }

    private void beginDoorSequence(ServerLevel sl, ServerPlayer player, boolean unlockingStarDoor) {
        Vec3 center = getDoorCenter();
        // Door normal along local +Z: (sin(yaw), 0, cos(yaw))
        double rad = Math.toRadians(getBaseYawDeg());
        double nx = Math.sin(rad);
        double nz = Math.cos(rad);
        double dot = (player.getX() - center.x) * nx + (player.getZ() - center.z) * nz;
        // Player on +Z side walks toward -Z (swing sign = -1); player on -Z side walks toward +Z (swing sign = +1)
        int walkDir = (dot >= 0.0) ? -1 : 1;

        // Right-hand rule on local +X leaf: +90 deg swings into local -Z; -90 deg swings into local +Z!
        // So swingSign = -walkDir ALWAYS pushes the door cleanly AWAY from Mario in his walk direction!
        this.entityData.set(DATA_SWING_SIGN, -walkDir);
        this.openTimer = 1;
        this.totalAnimTicks = unlockingStarDoor ? 64 : 52;
        this.activeUserUuid = player.getUUID();
        this.pendingWarpTick = getWarpTo().isEmpty() ? -1 : 22;

        // Open twin double door symmetrically inward into the destination room!
        Sm64DoorEntity twin = findPairedTwin(sl);
        if (twin != null && twin.openTimer == 0) {
            twin.entityData.set(DATA_SWING_SIGN, walkDir);
            twin.openTimer = 1;
            twin.totalAnimTicks = this.totalAnimTicks;
            twin.pendingWarpTick = -1; // Primary door handles the warp
        }

        // Compute clean start & exit spots directly on opposite sides of the doorway!
        Vec3 doorMid = (twin != null) ? center.add(twin.getDoorCenter()).scale(0.5) : center;
        double exitDist = getWarpTo().isEmpty() ? 1.85 : 1.15;
        double exitX = doorMid.x + nx * walkDir * exitDist;
        double exitZ = doorMid.z + nz * walkDir * exitDist;

        // Determine facing yaw along walk direction
        float walkYaw = (float) Math.toDegrees(Math.atan2(-(nx * walkDir), nz * walkDir));

        Sm64Network.sendToPlayer(player, new Sm64DoorPacket(
                Sm64DoorPacket.S2C_DOOR_OPEN_CUTSCENE,
                this.getId(),
                getStarsRequired(),
                0,
                isStarSlidingDoor(),
                unlockingStarDoor,
                doorMid.x, this.getY(), doorMid.z,
                walkYaw,
                exitX, this.getY(), exitZ
        ));
    }

    private Sm64DoorEntity findPairedTwin(ServerLevel sl) {
        if (!isDoubleDoor()) {
            return null;
        }
        List<Sm64DoorEntity> nearby = sl.getEntitiesOfClass(Sm64DoorEntity.class, this.getBoundingBox().inflate(2.8),
                d -> d != this && d.isDoubleDoor() && d.getDoorModel().equals(this.getDoorModel()));
        return nearby.isEmpty() ? null : nearby.get(0);
    }

    @Override
    public void tick() {
        super.tick();
        this.prevOpenProgress = getOpenProgress();

        if (!this.level().isClientSide && this.level() instanceof ServerLevel sl) {
            if (cooldownTicks > 0) {
                cooldownTicks--;
            }

            if (openTimer > 0) {
                openTimer++;
                // Smooth SM64 door curve: open (0..14), hold open (14..38), close (38..52)
                float prog;
                int closeStart = totalAnimTicks - 14;
                if (openTimer <= 14) {
                    prog = Mth.sin((openTimer / 14.0f) * Mth.HALF_PI);
                } else if (openTimer <= closeStart) {
                    prog = 1.0f;
                } else if (openTimer <= totalAnimTicks) {
                    float f = (openTimer - closeStart) / 14.0f;
                    prog = Mth.cos(f * Mth.HALF_PI);
                } else {
                    prog = 0.0f;
                    openTimer = 0;
                    cooldownTicks = 24;
                    activeUserUuid = null;
                    pendingWarpTick = -1;
                }
                this.entityData.set(DATA_OPEN_PROGRESS, Mth.clamp(prog, 0.0f, 1.0f));

                // Execute room warp transition smoothly while door is wide open!
                if (pendingWarpTick > 0 && openTimer == pendingWarpTick && activeUserUuid != null) {
                    ServerPlayer sp = sl.getServer().getPlayerList().getPlayer(activeUserUuid);
                    if (sp != null && Sm64Dimension.isMushroomKingdom(sp.level())) {
                        String dest = getWarpTo();
                        if ("lobby".equals(dest)) {
                            Sm64Warper.warpToZone(sp, Sm64Dimension.Zone.LOBBY, Sm64TransitionPacket.DOOR_FADE);
                        } else if ("courtyard_steps".equals(dest)) {
                            Sm64Warper.warpToCourtyardFrontSteps(sp);
                        }
                    }
                    pendingWarpTick = -1;
                }
            } else if (cooldownTicks == 0 && this.tickCount % 3 == 0) {
                // Authentic 1996 SM64: walking right up against a door automatically opens it!
                Vec3 center = getDoorCenter();
                for (ServerPlayer sp : sl.players()) {
                    if (sp.isSpectator() || sp.isPassenger()) continue;
                    double dx = sp.getX() - center.x;
                    double dz = sp.getZ() - center.z;
                    double dy = Math.abs(sp.getY() - this.getY());
                    if (dy < 1.8 && (dx * dx + dz * dz) < 1.32 * 1.32) {
                        // Only trigger when moving toward the door (prevents re-triggering right after spawning!)
                        Vec3 vel = sp.getDeltaMovement();
                        if (vel.horizontalDistanceSqr() > 0.0025 || !getWarpTo().isEmpty()) {
                            tryOpenForPlayer(sp, false);
                            break;
                        }
                    }
                }
            }
        } else {
            // Client-side: solid N64 collision box centered on door leaf (-0.70..+0.70) while closed (< 0.35 open)
            final String key = "door_" + this.getId();
            if (getOpenProgress() < 0.35f) {
                final Vec3 pos = this.position();
                final float yaw = getBaseYawDeg();
                DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () ->
                        Sm64DynamicCollision.updateBoxCollision(key, pos, yaw, -0.71f, 0.0f, -0.25f, 0.71f, 2.38f, 0.25f));
            } else {
                DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> Sm64DynamicCollision.removeCollision(key));
            }
        }
    }

    @Override
    public void onClientRemoval() {
        super.onClientRemoval();
        final String key = "door_" + this.getId();
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> Sm64DynamicCollision.removeCollision(key));
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        if (tag.contains("Model")) {
            configure(
                    tag.getString("Model"),
                    tag.getFloat("BaseYaw"),
                    tag.getInt("StarsReq"),
                    tag.getBoolean("DoubleDoor"),
                    tag.getString("WarpTo")
            );
        }
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.putString("Model", getDoorModel());
        tag.putFloat("BaseYaw", getBaseYawDeg());
        tag.putInt("StarsReq", getStarsRequired());
        tag.putBoolean("DoubleDoor", isDoubleDoor());
        tag.putString("WarpTo", getWarpTo());
    }

    @Override
    public boolean isNoGravity() {
        return true;
    }

    @Override
    public boolean isPickable() {
        return true;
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
