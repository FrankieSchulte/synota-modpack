package com.synota.mario64.network;

import com.synota.mario64.client.ClientPacketBridge;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/**
 * S2C packet driving authentic 1996 SM64 Door opening, Star Door unlock bursts,
 * locked Star Door rejection dialog, and locked-camera walk-through animations!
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
    public static final byte S2C_DOOR_OPEN_CUTSCENE = 1;
    public static final byte S2C_DOOR_LOCKED = 2;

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
        ctx.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientPacketBridge.handleDoorPacket(msg)));
        ctx.setPacketHandled(true);
    }
}
