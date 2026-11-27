package com.synota.mario64.network;

import com.synota.mario64.movement.Sm64MovementPhysics;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/**
 * C2S packet syncing client-initiated SM64 movement maneuvers and Launch Cannon firing to the server.
 */
public record Sm64MovePacket(byte action, float dirX, float dirY, float dirZ) {
    public static final byte ACTION_JUMP_1 = 1;
    public static final byte ACTION_JUMP_2 = 2;
    public static final byte ACTION_JUMP_3 = 3;
    public static final byte ACTION_LONG_JUMP = 4;
    public static final byte ACTION_BACKFLIP = 5;
    public static final byte ACTION_GROUND_POUND_START = 6;
    public static final byte ACTION_GROUND_POUND_LAND = 7;
    public static final byte ACTION_WALL_KICK = 8;
    public static final byte ACTION_CANNON_FIRE = 9;
    public static final byte ACTION_PUNCH_HIT = 10;

    public static void encode(Sm64MovePacket msg, FriendlyByteBuf buf) {
        buf.writeByte(msg.action);
        buf.writeFloat(msg.dirX);
        buf.writeFloat(msg.dirY);
        buf.writeFloat(msg.dirZ);
    }

    public static Sm64MovePacket decode(FriendlyByteBuf buf) {
        return new Sm64MovePacket(buf.readByte(), buf.readFloat(), buf.readFloat(), buf.readFloat());
    }

    public static void handle(Sm64MovePacket msg, Supplier<NetworkEvent.Context> ctxSupplier) {
        NetworkEvent.Context ctx = ctxSupplier.get();
        ctx.enqueueWork(() -> {
            ServerPlayer player = ctx.getSender();
            if (player != null) {
                Sm64MovementPhysics.handleServerAction(player, msg);
            }
        });
        ctx.setPacketHandled(true);
    }
}
