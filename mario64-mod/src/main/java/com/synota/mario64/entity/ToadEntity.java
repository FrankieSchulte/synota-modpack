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
 * Authentic 1996 Peach's Castle Grand Lobby Toad (bhvToadMessage / toad.sm64skel)!
 * Speaks verbatim 1996 US dialogs (DIALOG_133, DIALOG_134 / DIALOG_076, DIALOG_135);
 * Lobby Toad #2 gifts the hidden Toad Castle Secret Power Star once players reach >= 3 Stars!
 */
public class ToadEntity extends Entity {
    private static final EntityDataAccessor<Integer> DATA_TOAD_INDEX =
            SynchedEntityData.defineId(ToadEntity.class, EntityDataSerializers.INT);

    private static final List<String> LINES_DIALOG_133 = List.of(
            "Am I glad to see you! The",
            "Princess...and I...and,",
            "well, everybody...we're all",
            "trapped inside the castle",
            "walls.",
            "Bowser has stolen the",
            "castle's Stars, and he's",
            "using their power to",
            "create his own world in",
            "the paintings and walls.",
            "Please recover the Power",
            "Stars! As you find them,",
            "you can use their power",
            "to open the doors that",
            "Bowser has sealed.",
            "There are four rooms on",
            "the first floor. Start in",
            "the one with the painting",
            "of Bob-omb inside."
    );

    private static final List<String> LINES_DIALOG_134 = List.of(
            "The names of the Stars",
            "are also hints for",
            "finding them. They are",
            "displayed at the beginning",
            "of each course.",
            "You can collect the Stars",
            "in any order. You won't",
            "find some Stars, enemies",
            "or items unless you select",
            "a specific Star.",
            "Come back and talk to me",
            "once you've recovered 3",
            "Power Stars--I might have",
            "a surprise for you!"
    );

    private static final List<String> LINES_DIALOG_076 = List.of(
            "Thanks to the power of",
            "the Stars, life is",
            "returning to the castle.",
            "Please, Mario, you have",
            "to give Bowser the boot!",
            "Oh, by the way, look what",
            "I found! Take this hidden",
            "Power Star to help rescue",
            "Princess Peach!"
    );

    private static final List<String> LINES_DIALOG_135 = List.of(
            "It was Bowser who stole",
            "the Stars. I saw him with",
            "my own eyes!",
            "He's hidden six Stars in",
            "each course, but you",
            "won't find all of them in",
            "some courses until you",
            "press the Cap Switches.",
            "Try standing on the Sun",
            "Carpet in the center of",
            "the lobby and looking",
            "straight up into the light!"
    );

    public ToadEntity(EntityType<? extends ToadEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    public void setToadIndex(int idx) {
        this.entityData.set(DATA_TOAD_INDEX, idx);
    }

    public int getToadIndex() {
        return this.entityData.get(DATA_TOAD_INDEX);
    }

    public List<String> getDialogLines(int currentStarCount) {
        return switch (getToadIndex()) {
            case 1 -> (currentStarCount >= 3) ? LINES_DIALOG_076 : LINES_DIALOG_134;
            case 2 -> LINES_DIALOG_135;
            default -> LINES_DIALOG_133;
        };
    }

    @Override
    protected void defineSynchedData() {
        this.entityData.define(DATA_TOAD_INDEX, 0);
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
            this.setYRot((float) (Math.toDegrees(Math.atan2(dz, dx)) - 90.0));
        }
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        setToadIndex(tag.getInt("ToadIndex"));
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.putInt("ToadIndex", getToadIndex());
    }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }
}
