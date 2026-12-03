package com.synota.oracle.network;

import com.synota.oracle.client.VerityClientPacketHandler;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

/**
 * Optional S2C NeoForge 1.21.1 payload channel for Verity's animated yellow smiley HUD &amp; chunked voice audio.
 *
 * <p>Registered as {@code optional()} so vanilla / server-only clients connect cleanly without needing
 * {@code synota_oracle} installed.
 */
public final class OracleNetwork {
    private static final String PROTOCOL_VERSION = "3";
    public static final int AUDIO_CHUNK_SIZE = 20_000;

    private OracleNetwork() {}

    public static void onRegisterPayloads(final RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar(PROTOCOL_VERSION).optional();
        registrar.playToClient(
                VerityStatePacket.TYPE,
                VerityStatePacket.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(() -> VerityClientPacketHandler.handleState(payload))
        );
        registrar.playToClient(
                VerityAudioChunkPacket.TYPE,
                VerityAudioChunkPacket.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(() -> VerityClientPacketHandler.handleAudioChunk(payload))
        );
        registrar.playToServer(
                VerityVoiceQueryPacket.TYPE,
                VerityVoiceQueryPacket.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(() -> {
                    if (context.player() instanceof ServerPlayer sp) {
                        VerityVoiceQueryHandler.handleChunk(sp, payload);
                    }
                })
        );
    }

    public static boolean sendVoiceQueryToServer(int queryId, byte[] wav16k, int sampleRate) {
        return VerityClientPacketHandler.sendVoiceQueryChunks(queryId, wav16k, sampleRate);
    }

    public static boolean hasClientMod(ServerPlayer player) {
        if (player == null || player.connection == null) {
            return false;
        }
        try {
            return player.connection.hasChannel(VerityStatePacket.TYPE);
        } catch (Throwable ignored) {
            return false;
        }
    }

    public static void sendToPlayerIfPresent(ServerPlayer player, CustomPacketPayload packet) {
        if (hasClientMod(player)) {
            PacketDistributor.sendToPlayer(player, packet);
        }
    }

    /**
     * Streams a compact 16 kHz µ-law voice buffer to a single player in 20 KB chunks.
     */
    public static void sendAudioToPlayer(ServerPlayer player, int streamId, byte[] ulaw16k, int sampleRate) {
        if (!hasClientMod(player) || ulaw16k == null || ulaw16k.length == 0) {
            return;
        }
        int totalChunks = (ulaw16k.length + AUDIO_CHUNK_SIZE - 1) / AUDIO_CHUNK_SIZE;
        for (int idx = 0; idx < totalChunks; idx++) {
            int offset = idx * AUDIO_CHUNK_SIZE;
            int len = Math.min(AUDIO_CHUNK_SIZE, ulaw16k.length - offset);
            byte[] slice = new byte[len];
            System.arraycopy(ulaw16k, offset, slice, 0, len);
            PacketDistributor.sendToPlayer(
                    player,
                    new VerityAudioChunkPacket(streamId, idx, totalChunks, sampleRate, slice)
            );
        }
    }
}
