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
        int bestCourseCoins,
        String stageId,
        String zoneName,
        boolean inCourse,
        boolean wingCapUnlocked,
        boolean cannonsUnlocked
) {
    public static void encode(SyncSm64HudPacket msg, FriendlyByteBuf buf) {
        buf.writeVarInt(msg.stars.size());
        for (String s : msg.stars) {
            buf.writeUtf(s, 64);
        }
        buf.writeVarInt(msg.coins);
        buf.writeVarInt(msg.redCoins);
        buf.writeVarInt(msg.bestCourseCoins);
        buf.writeUtf(msg.stageId, 32);
        buf.writeUtf(msg.zoneName, 64);
        buf.writeBoolean(msg.inCourse);
        buf.writeBoolean(msg.wingCapUnlocked);
        buf.writeBoolean(msg.cannonsUnlocked);
    }

    public static SyncSm64HudPacket decode(FriendlyByteBuf buf) {
        int count = buf.readVarInt();
        Set<String> stars = new HashSet<>(count);
        for (int i = 0; i < count; i++) {
            stars.add(buf.readUtf(64));
        }
        int coins = buf.readVarInt();
        int redCoins = buf.readVarInt();
        int bestCourseCoins = buf.readVarInt();
        String stageId = buf.readUtf(32);
        String zoneName = buf.readUtf(64);
        boolean inCourse = buf.readBoolean();
        boolean wingCapUnlocked = buf.readBoolean();
        boolean cannonsUnlocked = buf.readBoolean();
        return new SyncSm64HudPacket(stars, coins, redCoins, bestCourseCoins, stageId, zoneName, inCourse, wingCapUnlocked, cannonsUnlocked);
    }

    public static void handle(SyncSm64HudPacket msg, Supplier<NetworkEvent.Context> ctxSupplier) {
        NetworkEvent.Context ctx = ctxSupplier.get();
        ctx.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientPacketBridge.handleSyncHud(msg)));
        ctx.setPacketHandled(true);
    }
}
