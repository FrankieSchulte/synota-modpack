package com.synota.oracle.network;

import com.synota.oracle.SynotaOracle;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * Chunked optional C2S NeoForge 1.21.1 payload carrying compact 16 kHz 16-bit mono WAV audio
 * captured via Push-to-Talk ("Talk to Verity") for server-side Speech-to-Text + RAG query relay.
 */
public final class VerityVoiceQueryPacket implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<VerityVoiceQueryPacket> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(SynotaOracle.MOD_ID, "verity_voice_query"));

    public static final int MAX_CHUNK_BYTES = 24_576;

    public static final StreamCodec<FriendlyByteBuf, VerityVoiceQueryPacket> STREAM_CODEC =
            StreamCodec.ofMember(VerityVoiceQueryPacket::write, VerityVoiceQueryPacket::decode);

    private final int queryId;
    private final int chunkIndex;
    private final int totalChunks;
    private final int sampleRate;
    private final byte[] wavChunk;

    public VerityVoiceQueryPacket(int queryId, int chunkIndex, int totalChunks, int sampleRate, byte[] wavChunk) {
        this.queryId = queryId;
        this.chunkIndex = chunkIndex;
        this.totalChunks = totalChunks;
        this.sampleRate = sampleRate;
        this.wavChunk = wavChunk == null ? new byte[0] : wavChunk;
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public int queryId() {
        return queryId;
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

    public byte[] wavChunk() {
        return wavChunk;
    }

    private void write(FriendlyByteBuf buf) {
        buf.writeVarInt(this.queryId);
        buf.writeVarInt(this.chunkIndex);
        buf.writeVarInt(this.totalChunks);
        buf.writeVarInt(this.sampleRate);
        buf.writeByteArray(this.wavChunk);
    }

    public static VerityVoiceQueryPacket decode(FriendlyByteBuf buf) {
        int queryId = buf.readVarInt();
        int chunkIndex = buf.readVarInt();
        int totalChunks = buf.readVarInt();
        int sampleRate = buf.readVarInt();
        byte[] data = buf.readByteArray(MAX_CHUNK_BYTES);
        return new VerityVoiceQueryPacket(queryId, chunkIndex, totalChunks, sampleRate, data);
    }
}
