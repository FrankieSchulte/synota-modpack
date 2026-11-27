package com.synota.mario64.network;

import com.synota.mario64.client.ClientPacketBridge;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/**
 * Broadcasts a 3D liquid splash impact on a PaintingPortalBlockEntity to all nearby clients
 * so the painting visibly splashes and ripples outward from the exact UV entry point!
 */
public record PaintingSplashPacket(BlockPos pos, float u, float v, float strength) {
    public static void encode(PaintingSplashPacket msg, FriendlyByteBuf buf) {
        buf.writeBlockPos(msg.pos);
        buf.writeFloat(msg.u);
        buf.writeFloat(msg.v);
        buf.writeFloat(msg.strength);
    }

    public static PaintingSplashPacket decode(FriendlyByteBuf buf) {
        return new PaintingSplashPacket(buf.readBlockPos(), buf.readFloat(), buf.readFloat(), buf.readFloat());
    }

    public static void handle(PaintingSplashPacket msg, Supplier<NetworkEvent.Context> ctxSupplier) {
        NetworkEvent.Context ctx = ctxSupplier.get();
        ctx.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientPacketBridge.handlePaintingSplash(msg)));
        ctx.setPacketHandled(true);
    }
}
