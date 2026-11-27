package com.synota.core.network;

import com.synota.core.client.ClientProgressState;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/**
 * Syncs the player's live unbanked carried copper total (inventory + wallets) and current death-stakes
 * coin loss percentage so the Terraria Coin HUD and expandable Frontier Guild Drawer stay 100% accurate.
 */
public record SyncCoinBalancePacket(
        long carriedCopper,
        int unbankedRiskPercent,
        boolean silentInitial
) {
    public static void encode(SyncCoinBalancePacket pkt, FriendlyByteBuf buf) {
        buf.writeVarLong(pkt.carriedCopper);
        buf.writeVarInt(pkt.unbankedRiskPercent);
        buf.writeBoolean(pkt.silentInitial);
    }

    public static SyncCoinBalancePacket decode(FriendlyByteBuf buf) {
        long carried = buf.readVarLong();
        int riskPct = buf.readVarInt();
        boolean silent = buf.readBoolean();
        return new SyncCoinBalancePacket(carried, riskPct, silent);
    }

    public static void handle(SyncCoinBalancePacket pkt, Supplier<NetworkEvent.Context> ctxSupplier) {
        NetworkEvent.Context ctx = ctxSupplier.get();
        ctx.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () ->
                ClientProgressState.applyCoinBalanceSync(pkt.carriedCopper, pkt.unbankedRiskPercent, pkt.silentInitial)
        ));
        ctx.setPacketHandled(true);
    }
}
