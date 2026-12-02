package com.synota.core.network;

import com.synota.core.SynotaCore;
import com.synota.core.economy.WalletCoinCondenser;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record WalletActionPacket(Action action) implements CustomPacketPayload {
    public enum Action {
        QUERY_STATE,
        TOGGLE_AUTO_PICKUP,
        BREAK_DOWN_LOWEST,
        BREAK_DOWN_HIGHEST
    }

    public static final Type<WalletActionPacket> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(SynotaCore.MOD_ID, "wallet_action"));

    public static final StreamCodec<FriendlyByteBuf, WalletActionPacket> STREAM_CODEC =
            StreamCodec.of(WalletActionPacket::encode, WalletActionPacket::decode);

    public WalletActionPacket {
        action = action == null ? Action.QUERY_STATE : action;
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    private static void encode(FriendlyByteBuf buf, WalletActionPacket pkt) {
        buf.writeEnum(pkt.action);
    }

    private static WalletActionPacket decode(FriendlyByteBuf buf) {
        return new WalletActionPacket(buf.readEnum(Action.class));
    }

    public static void handle(WalletActionPacket pkt, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player) {
                WalletCoinCondenser.handleWalletAction(player, pkt.action);
            }
        });
    }
}
