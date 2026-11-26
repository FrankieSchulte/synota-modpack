package com.synota.core.network;

import com.synota.core.client.ClientProgressState;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Supplier;

public record SyncPlayerProgressPacket(
        int partyTier,
        int techTier,
        int magicTier,
        Map<String, Integer> biomeOverrides
) {
    public static void encode(SyncPlayerProgressPacket pkt, FriendlyByteBuf buf) {
        buf.writeVarInt(pkt.partyTier);
        buf.writeVarInt(pkt.techTier);
        buf.writeVarInt(pkt.magicTier);
        buf.writeVarInt(pkt.biomeOverrides.size());
        pkt.biomeOverrides.forEach((k, v) -> {
            buf.writeUtf(k, 128);
            buf.writeVarInt(v);
        });
    }

    public static SyncPlayerProgressPacket decode(FriendlyByteBuf buf) {
        int party = buf.readVarInt();
        int tech = buf.readVarInt();
        int magic = buf.readVarInt();
        int count = buf.readVarInt();
        Map<String, Integer> overrides = new HashMap<>(count);
        for (int i = 0; i < count; i++) {
            overrides.put(buf.readUtf(128), buf.readVarInt());
        }
        return new SyncPlayerProgressPacket(party, tech, magic, overrides);
    }

    public static void handle(SyncPlayerProgressPacket pkt, Supplier<NetworkEvent.Context> ctxSupplier) {
        NetworkEvent.Context ctx = ctxSupplier.get();
        ctx.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () ->
                ClientProgressState.applyServerSync(pkt.partyTier, pkt.techTier, pkt.magicTier, pkt.biomeOverrides)
        ));
        ctx.setPacketHandled(true);
    }
}
