package com.synota.core.network;

import com.synota.core.client.ClientProgressState;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public record ShowToastPacket(
        Kind kind,
        String title,
        String subtitle
) {
    public enum Kind {
        INFO,
        UNLOCK,
        LOCKED,
        DEATH_STAKES
    }

    public static void encode(ShowToastPacket pkt, FriendlyByteBuf buf) {
        buf.writeEnum(pkt.kind);
        buf.writeUtf(pkt.title, 140);
        buf.writeUtf(pkt.subtitle, 240);
    }

    public static ShowToastPacket decode(FriendlyByteBuf buf) {
        Kind kind = buf.readEnum(Kind.class);
        String title = buf.readUtf(140);
        String subtitle = buf.readUtf(240);
        return new ShowToastPacket(kind, title, subtitle);
    }

    public static void handle(ShowToastPacket pkt, Supplier<NetworkEvent.Context> ctxSupplier) {
        NetworkEvent.Context ctx = ctxSupplier.get();
        ctx.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () ->
                ClientProgressState.pushToast(pkt.kind, pkt.title, pkt.subtitle)
        ));
        ctx.setPacketHandled(true);
    }
}
