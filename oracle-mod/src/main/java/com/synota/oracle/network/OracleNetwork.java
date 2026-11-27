package com.synota.oracle.network;

import com.synota.oracle.SynotaOracle;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

import java.util.Optional;

/**
 * Optional S2C Forge network channel for Verity's animated yellow smiley HUD & chunked voice audio.
 *
 * <p>Both client and server version predicates return {@code true} so vanilla / server-only clients
 * connect cleanly without needing {@code synota_oracle} installed.
 */
public final class OracleNetwork {
    private static final String PROTOCOL_VERSION = "1";
    public static final int AUDIO_CHUNK_SIZE = 20_000;

    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            ResourceLocation.fromNamespaceAndPath(SynotaOracle.MOD_ID, "main"),
            () -> PROTOCOL_VERSION,
            version -> true,
            version -> true
    );

    private static int nextId = 0;

    private OracleNetwork() {}

    public static void register() {
        CHANNEL.registerMessage(
                nextId++,
                VerityStatePacket.class,
                VerityStatePacket::encode,
                VerityStatePacket::decode,
                VerityStatePacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_CLIENT)
        );
        CHANNEL.registerMessage(
                nextId++,
                VerityAudioChunkPacket.class,
                VerityAudioChunkPacket::encode,
                VerityAudioChunkPacket::decode,
                VerityAudioChunkPacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_CLIENT)
        );
    }

    public static boolean hasClientMod(ServerPlayer player) {
        if (player == null || player.connection == null) {
            return false;
        }
        try {
            return CHANNEL.isRemotePresent(player.connection.connection);
        } catch (Throwable ignored) {
            return false;
        }
    }

    public static void sendToPlayerIfPresent(ServerPlayer player, Object packet) {
        if (hasClientMod(player)) {
            CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), packet);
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
            CHANNEL.send(
                    PacketDistributor.PLAYER.with(() -> player),
                    new VerityAudioChunkPacket(streamId, idx, totalChunks, sampleRate, slice)
            );
        }
    }
}
