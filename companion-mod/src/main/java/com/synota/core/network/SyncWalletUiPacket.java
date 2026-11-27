package com.synota.core.network;

import com.synota.core.client.WalletScreenButtons;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/**
 * S2C packet syncing the currently open Lightman's Currency wallet's Auto Pick-Up state to WalletScreenButtons.
 */
public record SyncWalletUiPacket(boolean autoPickupEnabled) {
    public static void encode(SyncWalletUiPacket pkt, FriendlyByteBuf buf) {
        buf.writeBoolean(pkt.autoPickupEnabled);
    }

    public static SyncWalletUiPacket decode(FriendlyByteBuf buf) {
        return new SyncWalletUiPacket(buf.readBoolean());
    }

    public static void handle(SyncWalletUiPacket pkt, Supplier<NetworkEvent.Context> ctxSupplier) {
        NetworkEvent.Context ctx = ctxSupplier.get();
        ctx.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () ->
                WalletScreenButtons.applyServerState(pkt.autoPickupEnabled)
        ));
        ctx.setPacketHandled(true);
    }
}
