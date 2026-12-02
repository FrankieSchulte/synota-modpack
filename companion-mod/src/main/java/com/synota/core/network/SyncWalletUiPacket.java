package com.synota.core.network;

import com.synota.core.SynotaCore;
import com.synota.core.client.WalletScreenButtons;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record SyncWalletUiPacket(boolean autoPickupEnabled) implements CustomPacketPayload {
    public static final Type<SyncWalletUiPacket> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(SynotaCore.MOD_ID, "sync_wallet_ui"));

    public static final StreamCodec<FriendlyByteBuf, SyncWalletUiPacket> STREAM_CODEC =
            StreamCodec.of(SyncWalletUiPacket::encode, SyncWalletUiPacket::decode);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    private static void encode(FriendlyByteBuf buf, SyncWalletUiPacket pkt) {
        buf.writeBoolean(pkt.autoPickupEnabled);
    }

    private static SyncWalletUiPacket decode(FriendlyByteBuf buf) {
        return new SyncWalletUiPacket(buf.readBoolean());
    }

    public static void handle(SyncWalletUiPacket pkt, IPayloadContext context) {
        context.enqueueWork(() -> WalletScreenButtons.applyServerState(pkt.autoPickupEnabled));
    }
}
