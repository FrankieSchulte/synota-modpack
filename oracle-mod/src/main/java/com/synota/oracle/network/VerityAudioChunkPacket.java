package com.synota.oracle.network;

import com.synota.oracle.client.VerityClientPacketHandler;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/**
 * Chunked S2C voice audio packet carrying compact 16 kHz mono µ-law speech samples for Verity.
 */
public final class VerityAudioChunkPacket {
    private final int streamId;
    private final int chunkIndex;
    private final int totalChunks;
    private final int sampleRate;
    private final byte[] ulawData;

    public VerityAudioChunkPacket(int streamId, int chunkIndex, int totalChunks, int sampleRate, byte[] ulawData) {
        this.streamId = streamId;
        this.chunkIndex = chunkIndex;
        this.totalChunks = totalChunks;
        this.sampleRate = sampleRate;
        this.ulawData = ulawData == null ? new byte[0] : ulawData;
    }

    public int streamId() {
        return streamId;
    }

    public int chunkIndex() {
        return chunkIndex;
    }

    public int totalChunks() {
        return totalChunks;
    }

    public int sampleRate() {
        return sampleRate;
    }

    public byte[] ulawData() {
        return ulawData;
    }

    public static void encode(VerityAudioChunkPacket pkt, FriendlyByteBuf buf) {
        buf.writeVarInt(pkt.streamId);
        buf.writeVarInt(pkt.chunkIndex);
        buf.writeVarInt(pkt.totalChunks);
        buf.writeVarInt(pkt.sampleRate);
        buf.writeByteArray(pkt.ulawData);
    }

    public static VerityAudioChunkPacket decode(FriendlyByteBuf buf) {
        int streamId = buf.readVarInt();
        int chunkIndex = buf.readVarInt();
        int totalChunks = buf.readVarInt();
        int sampleRate = buf.readVarInt();
        byte[] data = buf.readByteArray(24_576);
        return new VerityAudioChunkPacket(streamId, chunkIndex, totalChunks, sampleRate, data);
    }

    public static void handle(VerityAudioChunkPacket pkt, Supplier<NetworkEvent.Context> ctxSupplier) {
        NetworkEvent.Context ctx = ctxSupplier.get();
        ctx.enqueueWork(() ->
                DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> VerityClientPacketHandler.handleAudioChunk(pkt))
        );
        ctx.setPacketHandled(true);
    }
}
