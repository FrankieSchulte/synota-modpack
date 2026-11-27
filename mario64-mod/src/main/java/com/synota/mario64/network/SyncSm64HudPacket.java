package com.synota.mario64.network;

import com.synota.mario64.client.ClientPacketBridge;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.HashSet;
import java.util.Set;
import java.util.function.Supplier;

public record SyncSm64HudPacket(
        Set<String> stars,
        int coins,
        int redCoins,
        String zoneName,
        boolean inCourseOne
) {
    public static void encode(SyncSm64HudPacket msg, FriendlyByteBuf buf) {
        buf.writeVarInt(msg.stars.size());
        for (String s : msg.stars) {
            buf.writeUtf(s, 64);
        }
        buf.writeVarInt(msg.coins);
        buf.writeVarInt(msg.redCoins);
        buf.writeUtf(msg.zoneName, 64);
        buf.writeBoolean(msg.inCourseOne);
    }

    public static SyncSm64HudPacket decode(FriendlyByteBuf buf) {
        int count = buf.readVarInt();
        Set<String> stars = new HashSet<>(count);
        for (int i = 0; i < count; i++) {
            stars.add(buf.readUtf(64));
        }
        int coins = buf.readVarInt();
        int redCoins = buf.readVarInt();
        String zoneName = buf.readUtf(64);
        boolean inCourseOne = buf.readBoolean();
        return new SyncSm64HudPacket(stars, coins, redCoins, zoneName, inCourseOne);
    }

    public static void handle(SyncSm64HudPacket msg, Supplier<NetworkEvent.Context> ctxSupplier) {
        NetworkEvent.Context ctx = ctxSupplier.get();
        ctx.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientPacketBridge.handleSyncHud(msg)));
        ctx.setPacketHandled(true);
    }
}
