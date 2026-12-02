package com.synota.core.network;

import com.synota.core.SynotaCore;
import com.synota.core.client.ClientProgressState;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record SyncCoinBalancePacket(
        long carriedCopper,
        int unbankedRiskPercent,
        boolean silentInitial
) implements CustomPacketPayload {
    public static final Type<SyncCoinBalancePacket> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(SynotaCore.MOD_ID, "sync_coin_balance"));

    public static final StreamCodec<FriendlyByteBuf, SyncCoinBalancePacket> STREAM_CODEC =
            StreamCodec.of(SyncCoinBalancePacket::encode, SyncCoinBalancePacket::decode);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    private static void encode(FriendlyByteBuf buf, SyncCoinBalancePacket pkt) {
        buf.writeVarLong(Math.max(0L, pkt.carriedCopper));
        buf.writeVarInt(Math.max(0, Math.min(100, pkt.unbankedRiskPercent)));
        buf.writeBoolean(pkt.silentInitial);
    }

    private static SyncCoinBalancePacket decode(FriendlyByteBuf buf) {
        return new SyncCoinBalancePacket(
                buf.readVarLong(),
                buf.readVarInt(),
                buf.readBoolean()
        );
    }

    public static void handle(SyncCoinBalancePacket pkt, IPayloadContext context) {
        context.enqueueWork(() -> ClientProgressState.applyCoinBalanceSync(
                pkt.carriedCopper, pkt.unbankedRiskPercent, pkt.silentInitial
        ));
    }
}
