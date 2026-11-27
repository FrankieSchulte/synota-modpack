package com.synota.mario64.network;

import com.synota.mario64.client.ClientPacketBridge;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/**
 * S2C warp transition packet carrying wipe style, subtitle, and optional destination coordinates
 * so Retro64's native libsm64 Mario preloads the destination zone collision & teleports with zero rubberband!
 */
public record Sm64TransitionPacket(byte type, String subtitle, boolean hasDest, double destX, double destY, double destZ) {
    public static final byte PIPE_CIRCLE = 0;
    public static final byte PAINTING_SPLASH = 1;
    public static final byte DOOR_FADE = 2;
    public static final byte CANNON_LAUNCH = 3;

    public Sm64TransitionPacket(byte type, String subtitle) {
        this(type, subtitle, false, 0.0, 0.0, 0.0);
    }

    public static void encode(Sm64TransitionPacket msg, FriendlyByteBuf buf) {
        buf.writeByte(msg.type);
        buf.writeUtf(msg.subtitle, 96);
        buf.writeBoolean(msg.hasDest);
        if (msg.hasDest) {
            buf.writeDouble(msg.destX);
            buf.writeDouble(msg.destY);
            buf.writeDouble(msg.destZ);
        }
    }

    public static Sm64TransitionPacket decode(FriendlyByteBuf buf) {
        byte type = buf.readByte();
        String subtitle = buf.readUtf(96);
        boolean hasDest = buf.readBoolean();
        if (hasDest) {
            return new Sm64TransitionPacket(type, subtitle, true, buf.readDouble(), buf.readDouble(), buf.readDouble());
        }
        return new Sm64TransitionPacket(type, subtitle, false, 0.0, 0.0, 0.0);
    }

    public static void handle(Sm64TransitionPacket msg, Supplier<NetworkEvent.Context> ctxSupplier) {
        NetworkEvent.Context ctx = ctxSupplier.get();
        ctx.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientPacketBridge.handleTransition(msg)));
        ctx.setPacketHandled(true);
    }
}
