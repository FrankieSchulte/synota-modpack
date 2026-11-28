package com.synota.mario64.network;

import com.synota.mario64.client.ClientPacketBridge;
import com.synota.mario64.entity.Sm64DoorEntity;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/**
 * Bidirectional packet driving authentic 1996 SM64 Door interactions, Star Door unlocks,
 * locked Star Door rejection dialog, walk-through animations, AND destination room Door Closing cutscenes!
 */
public record Sm64DoorPacket(
        byte action,
        int doorEntityId,
        int starsRequired,
        int starsHave,
        boolean starSlidingDoor,
        boolean unlockingStarDoor,
        double doorX, double doorY, double doorZ,
        float walkYawDeg,
        double exitX, double exitY, double exitZ
) {
    // S2C actions
    public static final byte S2C_DOOR_OPEN_CUTSCENE = 1;
    public static final byte S2C_DOOR_LOCKED = 2;
    public static final byte S2C_DOOR_EXIT_CUTSCENE = 3; // Destination room door-closing arrival cutscene!

    // C2S actions
    public static final byte C2S_INTERACT_DOOR = 10;

    public static Sm64DoorPacket interactRequest(int doorEntityId) {
        return new Sm64DoorPacket(C2S_INTERACT_DOOR, doorEntityId, 0, 0, false, false, 0, 0, 0, 0, 0, 0, 0);
    }

    public static void encode(Sm64DoorPacket msg, FriendlyByteBuf buf) {
        buf.writeByte(msg.action);
        buf.writeVarInt(msg.doorEntityId);
        buf.writeVarInt(msg.starsRequired);
        buf.writeVarInt(msg.starsHave);
        buf.writeBoolean(msg.starSlidingDoor);
        buf.writeBoolean(msg.unlockingStarDoor);
        buf.writeDouble(msg.doorX);
        buf.writeDouble(msg.doorY);
        buf.writeDouble(msg.doorZ);
        buf.writeFloat(msg.walkYawDeg);
        buf.writeDouble(msg.exitX);
        buf.writeDouble(msg.exitY);
        buf.writeDouble(msg.exitZ);
    }

    public static Sm64DoorPacket decode(FriendlyByteBuf buf) {
        return new Sm64DoorPacket(
                buf.readByte(),
                buf.readVarInt(),
                buf.readVarInt(),
                buf.readVarInt(),
                buf.readBoolean(),
                buf.readBoolean(),
                buf.readDouble(),
                buf.readDouble(),
                buf.readDouble(),
                buf.readFloat(),
                buf.readDouble(),
                buf.readDouble(),
                buf.readDouble()
        );
    }

    public static void handle(Sm64DoorPacket msg, Supplier<NetworkEvent.Context> ctxSupplier) {
        NetworkEvent.Context ctx = ctxSupplier.get();
        if (msg.action < 10) {
            ctx.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientPacketBridge.handleDoorPacket(msg)));
        } else {
            ctx.enqueueWork(() -> {
                ServerPlayer player = ctx.getSender();
                if (player == null) {
                    return;
                }
                Entity e = player.level().getEntity(msg.doorEntityId);
                if (e instanceof Sm64DoorEntity door && player.distanceToSqr(door.getDoorCenter()) < 12.0) {
                    door.tryOpenForPlayer(player, true);
                }
            });
        }
        ctx.setPacketHandled(true);
    }
}
