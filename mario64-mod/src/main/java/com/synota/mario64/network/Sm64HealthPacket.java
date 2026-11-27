package com.synota.mario64.network;

import com.synota.mario64.client.ClientPacketBridge;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/**
 * S2C packet syncing exact 1996 SM64 health wedge damage/healing AND authentic ROM coin SFX
 * to Retro64's libsm64 Mario!
 * Positive wedgesDelta = heal (e.g. +1 Yellow Coin, +2 Red/Blue Coin -> +64 HP/frame up to 2176 = 0x0880).
 * Negative wedgesDelta = damage (e.g. -1 Goomba/Boulder, -2 Bob-omb/Chomp/King -> -64 HP/frame; < 256 fatal).
 * coinSoundType: 0 = none, 1 = yellow coin, 2 = red coin, 3 = blue coin.
 */
public record Sm64HealthPacket(int wedgesDelta, double srcX, double srcY, double srcZ, byte coinSoundType) {
    public static final byte SOUND_NONE = 0;
    public static final byte SOUND_COIN_YELLOW = 1;
    public static final byte SOUND_COIN_RED = 2;
    public static final byte SOUND_COIN_BLUE = 3;

    public Sm64HealthPacket(int wedgesDelta, double srcX, double srcY, double srcZ) {
        this(wedgesDelta, srcX, srcY, srcZ, SOUND_NONE);
    }

    public static void encode(Sm64HealthPacket msg, FriendlyByteBuf buf) {
        buf.writeVarInt(msg.wedgesDelta);
        buf.writeDouble(msg.srcX);
        buf.writeDouble(msg.srcY);
        buf.writeDouble(msg.srcZ);
        buf.writeByte(msg.coinSoundType);
    }

    public static Sm64HealthPacket decode(FriendlyByteBuf buf) {
        return new Sm64HealthPacket(buf.readVarInt(), buf.readDouble(), buf.readDouble(), buf.readDouble(), buf.readByte());
    }

    public static void handle(Sm64HealthPacket msg, Supplier<NetworkEvent.Context> ctxSupplier) {
        NetworkEvent.Context ctx = ctxSupplier.get();
        ctx.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientPacketBridge.handleHealth(msg)));
        ctx.setPacketHandled(true);
    }
}
