package com.synota.core.network;

import com.synota.core.economy.WalletCoinCondenser;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/**
 * C2S packet sent by Synota Core's injected WalletScreen buttons to query/toggle Auto Pick-Up
 * or perform a lossless 100:1 coin breakdown inside the currently open Lightman's Currency wallet.
 */
public record WalletActionPacket(Action action) {
    public enum Action {
        QUERY_STATE,
        TOGGLE_AUTO_PICKUP,
        BREAK_DOWN_LOWEST,
        BREAK_DOWN_HIGHEST
    }

    public static void encode(WalletActionPacket pkt, FriendlyByteBuf buf) {
        buf.writeEnum(pkt.action);
    }

    public static WalletActionPacket decode(FriendlyByteBuf buf) {
        return new WalletActionPacket(buf.readEnum(Action.class));
    }

    public static void handle(WalletActionPacket pkt, Supplier<NetworkEvent.Context> ctxSupplier) {
        NetworkEvent.Context ctx = ctxSupplier.get();
        ctx.enqueueWork(() -> {
            ServerPlayer sender = ctx.getSender();
            if (sender != null) {
                WalletCoinCondenser.handleWalletAction(sender, pkt.action);
            }
        });
        ctx.setPacketHandled(true);
    }
}
