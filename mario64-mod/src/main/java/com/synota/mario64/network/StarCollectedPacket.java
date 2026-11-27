package com.synota.mario64.network;

import com.synota.mario64.client.ClientPacketBridge;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.HashSet;
import java.util.Set;
import java.util.function.Supplier;

public record StarCollectedPacket(String starTitle, boolean isNewStar, boolean exitsCourse, Set<String> allStars) {
    public static void encode(StarCollectedPacket msg, FriendlyByteBuf buf) {
        buf.writeUtf(msg.starTitle, 96);
        buf.writeBoolean(msg.isNewStar);
        buf.writeBoolean(msg.exitsCourse);
        buf.writeVarInt(msg.allStars.size());
        for (String s : msg.allStars) {
            buf.writeUtf(s, 64);
        }
    }

    public static StarCollectedPacket decode(FriendlyByteBuf buf) {
        String title = buf.readUtf(96);
        boolean isNew = buf.readBoolean();
        boolean exits = buf.readBoolean();
        int n = buf.readVarInt();
        Set<String> set = new HashSet<>(n);
        for (int i = 0; i < n; i++) {
            set.add(buf.readUtf(64));
        }
        return new StarCollectedPacket(title, isNew, exits, set);
    }

    public static void handle(StarCollectedPacket msg, Supplier<NetworkEvent.Context> ctxSupplier) {
        NetworkEvent.Context ctx = ctxSupplier.get();
        ctx.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientPacketBridge.handleStarCollected(msg)));
        ctx.setPacketHandled(true);
    }
}
