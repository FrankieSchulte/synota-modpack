package com.synota.mario64.network;

import com.synota.mario64.client.ClientPacketBridge;
import com.synota.mario64.dimension.Sm64Dimension;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/**
 * Bidirectional multiplayer animation override sync packet!
 * Broadcasts native libsm64 MChar.animUpdate() override IDs (tree-hugging, handstand,
 * heavy King Bob-omb carry/throw, light Bob-omb carry/throw) from client -> server -> nearby clients
 * so all friends in multiplayer see each other's authentic 1996 SM64 skeletal animations!
 */
public record Sm64AnimSyncPacket(int playerEntityId, short animId, short animFrame, short animYaw) {
    public static void encode(Sm64AnimSyncPacket msg, FriendlyByteBuf buf) {
        buf.writeVarInt(msg.playerEntityId);
        buf.writeShort(msg.animId);
        buf.writeShort(msg.animFrame);
        buf.writeShort(msg.animYaw);
    }

    public static Sm64AnimSyncPacket decode(FriendlyByteBuf buf) {
        return new Sm64AnimSyncPacket(buf.readVarInt(), buf.readShort(), buf.readShort(), buf.readShort());
    }

    public static void handle(Sm64AnimSyncPacket msg, Supplier<NetworkEvent.Context> ctxSupplier) {
        NetworkEvent.Context ctx = ctxSupplier.get();
        ServerPlayer sender = ctx.getSender();
        if (sender != null) {
            // C2S: rebroadcast to all other players within 96 blocks in Mushroom Kingdom!
            ctx.enqueueWork(() -> {
                if (sender.level() instanceof ServerLevel sl && Sm64Dimension.isMushroomKingdom(sl)) {
                    Sm64AnimSyncPacket rebroadcast = new Sm64AnimSyncPacket(sender.getId(), msg.animId, msg.animFrame, msg.animYaw);
                    for (ServerPlayer other : sl.players()) {
                        if (other.getId() != sender.getId() && other.distanceToSqr(sender) <= 96.0 * 96.0) {
                            Sm64Network.sendToPlayer(other, rebroadcast);
                        }
                    }
                }
            });
        } else {
            // S2C: update remote player's native skeletal animation override table!
            ctx.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientPacketBridge.handleRemoteAnimSync(msg)));
        }
        ctx.setPacketHandled(true);
    }
}
