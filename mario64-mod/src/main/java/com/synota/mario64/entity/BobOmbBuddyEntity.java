package com.synota.mario64.entity;

import com.synota.mario64.dimension.Sm64ServerCollision;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraftforge.network.NetworkHooks;

import java.util.List;

/**
 * Authentic 1996 Friendly Pink Bob-omb Buddy (bhv_bobomb_buddy / bobomb_buddy.sm64skel)!
 * Speaks verbatim 1996 US Nintendo 64 Bob-omb Battlefield dialogs (DIALOG_001, DIALOG_002, DIALOG_004)
 * when Mario presses Attack/Destroy ([B]) nearby!
 */
public class BobOmbBuddyEntity extends Entity {
    public static final int DIALOG_START_MEADOW = 0; // DIALOG_001
    public static final int DIALOG_CANNON = 1;       // DIALOG_004
    public static final int DIALOG_ISLAND = 2;       // DIALOG_002

    private static final EntityDataAccessor<Integer> DATA_DIALOG_ID =
            SynchedEntityData.defineId(BobOmbBuddyEntity.class, EntityDataSerializers.INT);

    private static final List<String> LINES_DIALOG_001 = List.of(
            "Watch out! If you wander",
            "around here, you're liable",
            "to be PLASTERED by a",
            "water bomb!",
            "Those enemy Bob-ombs love",
            "to fight, and they're",
            "always finding ways to",
            "attack.",
            "This meadow has become",
            "a battlefield ever since",
            "the Big Bob-omb got his",
            "paws on the Power Star.",
            "Can you recover the Star",
            "for us? Cross the bridge",
            "and go left up the path",
            "to find the Big Bob-omb.",
            "Please come back to see",
            "me after you've retrieved",
            "the Power Star!"
    );

    private static final List<String> LINES_DIALOG_004 = List.of(
            "We're peace-loving",
            "Bob-ombs, so we don't use",
            "cannons.",
            "But if you'd like",
            "to blast off, we don't",
            "mind. Help yourself.",
            "We'll prepare all of the",
            "cannons in this course for",
            "you to use. Bon Voyage!"
    );

    private static final List<String> LINES_DIALOG_002 = List.of(
            "Hey, you! It's dangerous",
            "ahead, so listen up! Take",
            "my advice.",
            "Cross the two",
            "bridges ahead, then",
            "watch for falling",
            "water bombs.",
            "The Big Bob-omb at the",
            "top of the mountain is",
            "very powerful--don't let",
            "him grab you!",
            "We're Bob-omb Buddies,",
            "and we're on your side.",
            "You can talk to us",
            "whenever you'd like to!"
    );

    public BobOmbBuddyEntity(EntityType<? extends BobOmbBuddyEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    public void setDialogId(int id) {
        this.entityData.set(DATA_DIALOG_ID, id);
    }

    public int getDialogId() {
        return this.entityData.get(DATA_DIALOG_ID);
    }

    public List<String> getDialogLines() {
        return switch (getDialogId()) {
            case DIALOG_CANNON -> LINES_DIALOG_004;
            case DIALOG_ISLAND -> LINES_DIALOG_002;
            default -> LINES_DIALOG_001;
        };
    }

    @Override
    protected void defineSynchedData() {
        this.entityData.define(DATA_DIALOG_ID, DIALOG_START_MEADOW);
    }

    @Override
    public void tick() {
        super.tick();
        if (!this.level().isClientSide && this.tickCount == 1) {
            double fy = Sm64ServerCollision.sampleFloorY(this.getX(), this.getY(), this.getZ());
            if (!Double.isNaN(fy)) {
                this.setPos(this.getX(), fy, this.getZ());
            }
        }
        Player nearest = this.level().getNearestPlayer(this, 10.0);
        if (nearest != null) {
            double dx = nearest.getX() - this.getX();
            double dz = nearest.getZ() - this.getZ();
            float targetYaw = (float) (Math.toDegrees(Math.atan2(dz, dx)) - 90.0);
            this.setYRot(targetYaw);
        }
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        setDialogId(tag.getInt("DialogId"));
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.putInt("DialogId", getDialogId());
    }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }
}
