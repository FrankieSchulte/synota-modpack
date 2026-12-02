package com.synota.core.network;

import com.synota.core.SynotaCore;
import com.synota.core.client.ClientProgressState;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record ShowToastPacket(
        Kind kind,
        String title,
        String subtitle
) implements CustomPacketPayload {
    public enum Kind {
        INFO,
        UNLOCK,
        LOCKED,
        DEATH_STAKES
    }

    public static final Type<ShowToastPacket> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(SynotaCore.MOD_ID, "show_toast"));

    public static final StreamCodec<FriendlyByteBuf, ShowToastPacket> STREAM_CODEC =
            StreamCodec.of(ShowToastPacket::encode, ShowToastPacket::decode);

    public ShowToastPacket {
        kind = kind == null ? Kind.INFO : kind;
        title = title == null ? "" : title;
        subtitle = subtitle == null ? "" : subtitle;
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    private static void encode(FriendlyByteBuf buf, ShowToastPacket pkt) {
        buf.writeEnum(pkt.kind);
        buf.writeUtf(pkt.title, 128);
        buf.writeUtf(pkt.subtitle, 256);
    }

    private static ShowToastPacket decode(FriendlyByteBuf buf) {
        return new ShowToastPacket(
                buf.readEnum(Kind.class),
                buf.readUtf(128),
                buf.readUtf(256)
        );
    }

    public static void handle(ShowToastPacket pkt, IPayloadContext context) {
        context.enqueueWork(() -> ClientProgressState.pushToast(pkt.kind, pkt.title, pkt.subtitle));
    }
}
