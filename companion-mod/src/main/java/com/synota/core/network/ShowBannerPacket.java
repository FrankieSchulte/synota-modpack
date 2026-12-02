package com.synota.core.network;

import com.synota.core.SynotaCore;
import com.synota.core.client.ClientProgressState;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record ShowBannerPacket(
        Style style,
        int tierLevel,
        String title,
        String subtitle
) implements CustomPacketPayload {
    public enum Style {
        MILESTONE,
        BOSS_TRIUMPH,
        DANGER_WARNING,
        BIOME_PREVIEW
    }

    public static final Type<ShowBannerPacket> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(SynotaCore.MOD_ID, "show_banner"));

    public static final StreamCodec<FriendlyByteBuf, ShowBannerPacket> STREAM_CODEC =
            StreamCodec.of(ShowBannerPacket::encode, ShowBannerPacket::decode);

    public ShowBannerPacket {
        style = style == null ? Style.MILESTONE : style;
        title = title == null ? "" : title;
        subtitle = subtitle == null ? "" : subtitle;
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    private static void encode(FriendlyByteBuf buf, ShowBannerPacket pkt) {
        buf.writeEnum(pkt.style);
        buf.writeVarInt(pkt.tierLevel);
        buf.writeUtf(pkt.title, 128);
        buf.writeUtf(pkt.subtitle, 256);
    }

    private static ShowBannerPacket decode(FriendlyByteBuf buf) {
        return new ShowBannerPacket(
                buf.readEnum(Style.class),
                buf.readVarInt(),
                buf.readUtf(128),
                buf.readUtf(256)
        );
    }

    public static void handle(ShowBannerPacket pkt, IPayloadContext context) {
        context.enqueueWork(() -> ClientProgressState.pushMilestoneBanner(
                pkt.style, pkt.tierLevel, pkt.title, pkt.subtitle
        ));
    }
}
