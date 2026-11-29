package com.synota.mario64.entity;

import com.synota.mario64.client.sm64.Sm64DynamicCollision;
import com.synota.mario64.dimension.Sm64Dimension;
import com.synota.mario64.dimension.Sm64SavedData;
import com.synota.mario64.dimension.Sm64Warper;
import com.synota.mario64.network.Sm64DoorPacket;
import com.synota.mario64.network.Sm64Network;
import com.synota.mario64.network.Sm64ParticlePacket;
import com.synota.mario64.network.Sm64TransitionPacket;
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
    private boolean closingOnlyMode = false; // True during destination room Door Closing arrival cutscene!
    private final java.util.Map<UUID, Vec3> lastPlayerPos = new java.util.HashMap<>();
    private final java.util.Map<UUID, Long> ignorePlayerUntilMs = new java.util.HashMap<>();
    private final java.util.Set<UUID> mustLeaveDoorRadius = new java.util.HashSet<>();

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
            Sm64ParticlePacket.send(sl, Sm64ParticlePacket.SPARKLE, getDoorCenter().x, getY() + 1.4, getDoorCenter().z, 18, 0.9f, 1.0f, 0xFFE866);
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

    /**
     * Triggers the authentic 1996 SM64 destination-room Door Closing arrival cutscene!
     * Immediately opens this door (and its paired twin) wide behind the newly arrived player so the
     * player walks smoothly forward into the room while the doors swing shut behind them!
     */
    public void triggerArrivalDoorClose(ServerLevel sl, ServerPlayer player, Vec3 stepOutPos, float walkYawDeg) {
        Vec3 center = getDoorCenter();
        double rad = Math.toRadians(getBaseYawDeg());
        double nx = Math.sin(rad);
        double nz = Math.cos(rad);
        double dot = (stepOutPos.x - center.x) * nx + (stepOutPos.z - center.z) * nz;
        int walkDir = (dot >= 0.0) ? 1 : -1;

        long ignoreUntil = System.currentTimeMillis() + 3800L;
        this.closingOnlyMode = true;
        this.entityData.set(DATA_SWING_SIGN, -walkDir);
        this.entityData.set(DATA_OPEN_PROGRESS, 1.0f);
        this.openTimer = 1;
        this.totalAnimTicks = 32;
        this.pendingWarpTick = -1;
        this.cooldownTicks = 45;
        this.ignorePlayerUntilMs.put(player.getUUID(), ignoreUntil);
        this.mustLeaveDoorRadius.add(player.getUUID());
        this.lastPlayerPos.put(player.getUUID(), stepOutPos);

        Sm64DoorEntity twin = findPairedTwin(sl);
        if (twin != null) {
            twin.closingOnlyMode = true;
            twin.entityData.set(DATA_SWING_SIGN, walkDir);
            twin.entityData.set(DATA_OPEN_PROGRESS, 1.0f);
            twin.openTimer = 1;
            twin.totalAnimTicks = 32;
            twin.pendingWarpTick = -1;
            twin.cooldownTicks = 45;
            twin.ignorePlayerUntilMs.put(player.getUUID(), ignoreUntil);
            twin.mustLeaveDoorRadius.add(player.getUUID());
            twin.lastPlayerPos.put(player.getUUID(), stepOutPos);
        }

        Vec3 doorMid = (twin != null) ? center.add(twin.getDoorCenter()).scale(0.5) : center;
        Sm64Network.sendToPlayer(player, new Sm64DoorPacket(
                Sm64DoorPacket.S2C_DOOR_EXIT_CUTSCENE,
                this.getId(),
                0, 0,
                isStarSlidingDoor(),
                false,
                doorMid.x, this.getY(), doorMid.z,
                walkYawDeg,
                stepOutPos.x, this.getY(), stepOutPos.z
        ));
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
                float prog;
                if (closingOnlyMode) {
                    // Already wide open on room arrival -> hold 14 ticks while Mario steps forward -> smoothly swing shut!
                    if (openTimer <= 14) {
                        prog = 1.0f;
                    } else if (openTimer <= totalAnimTicks) {
                        float f = (openTimer - 14) / (float) Math.max(1, totalAnimTicks - 14);
                        prog = Mth.cos(f * Mth.HALF_PI);
                    } else {
                        prog = 0.0f;
                        openTimer = 0;
                        closingOnlyMode = false;
                        cooldownTicks = 32;
                    }
                } else {
                    // Normal SM64 door curve: open (0..14), hold open (14..closeStart), close (closeStart..total)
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
                        cooldownTicks = 28;
                        activeUserUuid = null;
                        pendingWarpTick = -1;
                    }
                }
                this.entityData.set(DATA_OPEN_PROGRESS, Mth.clamp(prog, 0.0f, 1.0f));

                // Execute room warp transition smoothly while door is wide open!
                if (!closingOnlyMode && pendingWarpTick > 0 && openTimer == pendingWarpTick && activeUserUuid != null) {
                    ServerPlayer sp = sl.getServer().getPlayerList().getPlayer(activeUserUuid);
                    if (sp != null && Sm64Dimension.isMushroomKingdom(sp.level())) {
                        String dest = getWarpTo();
                        if ("lobby".equals(dest)) {
                            Sm64Warper.warpToLobbyViaDoor(sp);
                        } else if ("courtyard_steps".equals(dest)) {
                            Sm64Warper.warpToCourtyardViaDoor(sp);
                        }
                    }
                    pendingWarpTick = -1;
                }
            } else if (cooldownTicks == 0 && this.tickCount % 2 == 0) {
                // Authentic 1996 SM64: ONLY open when actively walking TOWARD the door (never while standing still or walking away!),
                // AND respect arrival immunity so Courtyard <-> Lobby doors NEVER trap players in a bounce-back loop!
                Vec3 center = getDoorCenter();
                long nowMs = System.currentTimeMillis();
                for (ServerPlayer sp : sl.players()) {
                    if (sp.isSpectator() || sp.isPassenger()) continue;
                    UUID uid = sp.getUUID();
                    Vec3 curPos = sp.position();
                    Vec3 prevPos = lastPlayerPos.put(uid, curPos);
                    double dx = curPos.x - center.x;
                    double dz = curPos.z - center.z;
                    double distSq = dx * dx + dz * dz;

                    if (mustLeaveDoorRadius.contains(uid)) {
                        if (distSq > 2.35 * 2.35) {
                            mustLeaveDoorRadius.remove(uid);
                        } else {
                            continue;
                        }
                    }
                    if (nowMs < ignorePlayerUntilMs.getOrDefault(uid, 0L)) {
                        continue;
                    }

                    double dy = Math.abs(curPos.y - this.getY());
                    if (dy < 1.9 && distSq < 1.55 * 1.55 && prevPos != null) {
                        double mx = curPos.x - prevPos.x;
                        double mz = curPos.z - prevPos.z;
                        double moveSq = mx * mx + mz * mz;
                        if (moveSq > 0.0009 && distSq > 1e-4) {
                            // Require motion vector pointing meaningfully TOWARD the door leaf!
                            double towardDot = mx * (-dx) + mz * (-dz);
                            if (towardDot > 0.30 * Math.sqrt(moveSq * distSq)) {
                                tryOpenForPlayer(sp, false);
                                break;
                            }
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
