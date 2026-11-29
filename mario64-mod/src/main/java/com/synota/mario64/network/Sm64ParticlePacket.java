package com.synota.mario64.network;

import com.synota.mario64.client.ClientPacketBridge;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerLevel;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/**
 * Broadcasts authentic 1996 Super Mario 64 ROM particle bursts (decoded at runtime from
 * each client's local baserom.us.z64!) so ZERO vanilla Minecraft particles appear in SM64!
 */
public record Sm64ParticlePacket(
        int type,
        double x,
        double y,
        double z,
        int count,
        float spread,
        float scale,
        int tintRgb
) {
    public static final int SPARKLE = 0;       // actors/sparkle (6 frames, 32x32 RGBA16)
    public static final int WALK_SMOKE = 1;    // actors/walk_smoke (7 frames, 32x32 IA16)
    public static final int STOMP_SMOKE = 2;   // actors/stomp_smoke (6 frames, 32x32 IA16 — radial ring!)
    public static final int EXPLOSION = 3;     // actors/explosion (7 frames, 32x32 RGBA16)
    public static final int FLAME = 4;         // actors/flame (8 frames, 32x32 IA16)
    public static final int WATER_SPLASH = 5;  // actors/water_splash (8 frames, 32x64 RGBA16)
    public static final int WATER_BUBBLE = 6;  // actors/water_bubble (1 frame, 32x32 RGBA16)

    public static void send(ServerLevel level, int type, double x, double y, double z,
                            int count, float spread, float scale, int tintRgb) {
        Sm64Network.sendAround(
                level,
                BlockPos.containing(x, y, z),
                80.0,
                new Sm64ParticlePacket(type, x, y, z, count, spread, scale, tintRgb)
        );
    }

    public static void send(ServerLevel level, int type, double x, double y, double z,
                            int count, float spread, float scale) {
        send(level, type, x, y, z, count, spread, scale, 0xFFFFFF);
    }

    public static void encode(Sm64ParticlePacket msg, FriendlyByteBuf buf) {
        buf.writeByte(msg.type);
        buf.writeDouble(msg.x);
        buf.writeDouble(msg.y);
        buf.writeDouble(msg.z);
        buf.writeByte(Math.max(1, Math.min(32, msg.count)));
        buf.writeFloat(msg.spread);
        buf.writeFloat(msg.scale);
        buf.writeInt(msg.tintRgb);
    }

    public static Sm64ParticlePacket decode(FriendlyByteBuf buf) {
        return new Sm64ParticlePacket(
                buf.readByte() & 0xFF,
                buf.readDouble(),
                buf.readDouble(),
                buf.readDouble(),
                buf.readByte() & 0xFF,
                buf.readFloat(),
                buf.readFloat(),
                buf.readInt()
        );
    }

    public static void handle(Sm64ParticlePacket msg, Supplier<NetworkEvent.Context> ctxSupplier) {
        NetworkEvent.Context ctx = ctxSupplier.get();
        ctx.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientPacketBridge.handleParticle(msg)));
        ctx.setPacketHandled(true);
    }
}
