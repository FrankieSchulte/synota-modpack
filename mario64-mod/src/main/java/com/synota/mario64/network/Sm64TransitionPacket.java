package com.synota.mario64.network;

import com.synota.mario64.client.ClientPacketBridge;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public record Sm64TransitionPacket(byte type, String subtitle) {
    public static final byte PIPE_CIRCLE = 0;
    public static final byte PAINTING_SPLASH = 1;
    public static final byte DOOR_FADE = 2;

    public static void encode(Sm64TransitionPacket msg, FriendlyByteBuf buf) {
        buf.writeByte(msg.type);
        buf.writeUtf(msg.subtitle, 96);
    }

    public static Sm64TransitionPacket decode(FriendlyByteBuf buf) {
        return new Sm64TransitionPacket(buf.readByte(), buf.readUtf(96));
    }

    public static void handle(Sm64TransitionPacket msg, Supplier<NetworkEvent.Context> ctxSupplier) {
        NetworkEvent.Context ctx = ctxSupplier.get();
        ctx.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientPacketBridge.handleTransition(msg)));
        ctx.setPacketHandled(true);
    }
}
