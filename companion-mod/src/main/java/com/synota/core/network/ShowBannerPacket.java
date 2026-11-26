package com.synota.core.network;

import com.synota.core.client.ClientProgressState;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public record ShowBannerPacket(
        Style style,
        int tierLevel,
        String title,
        String subtitle
) {
    public enum Style {
        MILESTONE,
        BOSS_TRIUMPH,
        DANGER_WARNING,
        BIOME_PREVIEW
    }

    public static void encode(ShowBannerPacket pkt, FriendlyByteBuf buf) {
        buf.writeEnum(pkt.style);
        buf.writeVarInt(pkt.tierLevel);
        buf.writeUtf(pkt.title, 160);
        buf.writeUtf(pkt.subtitle, 240);
    }

    public static ShowBannerPacket decode(FriendlyByteBuf buf) {
        Style style = buf.readEnum(Style.class);
        int tier = buf.readVarInt();
        String title = buf.readUtf(160);
        String subtitle = buf.readUtf(240);
        return new ShowBannerPacket(style, tier, title, subtitle);
    }

    public static void handle(ShowBannerPacket pkt, Supplier<NetworkEvent.Context> ctxSupplier) {
        NetworkEvent.Context ctx = ctxSupplier.get();
        ctx.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () ->
                ClientProgressState.pushMilestoneBanner(pkt.style, pkt.tierLevel, pkt.title, pkt.subtitle)
        ));
        ctx.setPacketHandled(true);
    }
}
