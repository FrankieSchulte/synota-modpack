package com.synota.core.network;

import com.synota.core.SynotaCore;
import com.synota.core.client.ClientProgressState;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

public record SyncPlayerProgressPacket(
        int partyTier,
        int techTier,
        int magicTier,
        Map<String, Integer> biomeOverrides
) implements CustomPacketPayload {
    public static final Type<SyncPlayerProgressPacket> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(SynotaCore.MOD_ID, "sync_player_progress"));

    public static final StreamCodec<FriendlyByteBuf, SyncPlayerProgressPacket> STREAM_CODEC =
            StreamCodec.of(SyncPlayerProgressPacket::encode, SyncPlayerProgressPacket::decode);

    public SyncPlayerProgressPacket {
        biomeOverrides = biomeOverrides == null ? Map.of() : Collections.unmodifiableMap(new HashMap<>(biomeOverrides));
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    private static void encode(FriendlyByteBuf buf, SyncPlayerProgressPacket pkt) {
        buf.writeVarInt(pkt.partyTier);
        buf.writeVarInt(pkt.techTier);
        buf.writeVarInt(pkt.magicTier);
        buf.writeVarInt(pkt.biomeOverrides.size());
        for (Map.Entry<String, Integer> entry : pkt.biomeOverrides.entrySet()) {
            buf.writeUtf(entry.getKey(), 128);
            buf.writeVarInt(entry.getValue());
        }
    }

    private static SyncPlayerProgressPacket decode(FriendlyByteBuf buf) {
        int party = buf.readVarInt();
        int tech = buf.readVarInt();
        int magic = buf.readVarInt();
        int count = Math.min(512, buf.readVarInt());
        Map<String, Integer> map = new HashMap<>(count);
        for (int i = 0; i < count; i++) {
            String key = buf.readUtf(128);
            int val = buf.readVarInt();
            map.put(key, val);
        }
        return new SyncPlayerProgressPacket(party, tech, magic, map);
    }

    public static void handle(SyncPlayerProgressPacket pkt, IPayloadContext context) {
        context.enqueueWork(() -> ClientProgressState.applyServerSync(
                pkt.partyTier, pkt.techTier, pkt.magicTier, pkt.biomeOverrides
        ));
    }
}
