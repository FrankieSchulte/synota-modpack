package com.synota.oracle.network;

import com.synota.oracle.SynotaOracle;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * Chunked S2C NeoForge 1.21.1 payload carrying compact 16 kHz mono µ-law speech samples for Verity.
 */
public final class VerityAudioChunkPacket implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<VerityAudioChunkPacket> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(SynotaOracle.MOD_ID, "verity_audio_chunk"));

    public static final StreamCodec<FriendlyByteBuf, VerityAudioChunkPacket> STREAM_CODEC =
            StreamCodec.ofMember(VerityAudioChunkPacket::write, VerityAudioChunkPacket::decode);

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

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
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

    private void write(FriendlyByteBuf buf) {
        buf.writeVarInt(this.streamId);
        buf.writeVarInt(this.chunkIndex);
        buf.writeVarInt(this.totalChunks);
        buf.writeVarInt(this.sampleRate);
        buf.writeByteArray(this.ulawData);
    }

    public static VerityAudioChunkPacket decode(FriendlyByteBuf buf) {
        int streamId = buf.readVarInt();
        int chunkIndex = buf.readVarInt();
        int totalChunks = buf.readVarInt();
        int sampleRate = buf.readVarInt();
        byte[] data = buf.readByteArray(24_576);
        return new VerityAudioChunkPacket(streamId, chunkIndex, totalChunks, sampleRate, data);
    }
}
