package com.synota.oracle.network;

import com.synota.oracle.SynotaOracle;
import com.synota.oracle.admin.VerityAdminExecutor;
import com.synota.oracle.admin.VerityAdminManager;
import com.synota.oracle.chat.OracleChatFormatter;
import com.synota.oracle.command.OracleCommands;
import com.synota.oracle.config.OracleConfig;
import com.synota.oracle.context.WorldContextCollector;
import com.synota.oracle.context.WorldContextSnapshot;
import com.synota.oracle.entity.VerityCompanionManager;
import com.synota.oracle.entity.VerityEntity;
import com.synota.oracle.http.OracleHttpClient;
import com.synota.oracle.memory.ConversationMemory;
import com.synota.oracle.memory.VerityPlayerData;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.io.ByteArrayOutputStream;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Server-side reassembler, rate-limiter, and async relay for optional C2S Push-to-Talk voice queries
 * ({@link VerityVoiceQueryPacket} -> {@code POST /v1/ask-audio} -> transcript echo + Verity reply + TTS).
 */
public final class VerityVoiceQueryHandler {
    private static final int MAX_CHUNKS = 30;
    private static final int MAX_TOTAL_WAV_BYTES = 540_000; // ~16.5s of 16 kHz 16-bit mono WAV
    private static final long ASSEMBLY_TTL_MS = 12_000L;
    private static final int OP_PERMISSION_LEVEL = 2;
    private static final AtomicInteger STREAM_ID_GEN = new AtomicInteger(50_000);

    private static volatile ConversationMemory memory;
    private static volatile OracleHttpClient httpClient;

    private static final class PendingUpload {
        int queryId = -1;
        int totalChunks = 0;
        int accumulatedBytes = 0;
        long startedAtMs = 0L;
        final Map<Integer, byte[]> chunks = new ConcurrentHashMap<>();
    }

    private static final Map<UUID, PendingUpload> PENDING = new ConcurrentHashMap<>();

    private VerityVoiceQueryHandler() {}

    public static void init(ConversationMemory sharedMemory, OracleHttpClient sharedHttpClient) {
        memory = sharedMemory;
        httpClient = sharedHttpClient;
    }

    public static void onPlayerLogout(UUID playerId) {
        PENDING.remove(playerId);
    }

    public static void clearAll() {
        PENDING.clear();
    }

    public static void handleChunk(ServerPlayer player, VerityVoiceQueryPacket pkt) {
        if (player == null || pkt == null) {
            return;
        }
        int totalChunks = pkt.totalChunks();
        int idx = pkt.chunkIndex();
        byte[] chunk = pkt.wavChunk();
        if (totalChunks <= 0 || totalChunks > MAX_CHUNKS || idx < 0 || idx >= totalChunks
                || chunk == null || chunk.length == 0 || chunk.length > VerityVoiceQueryPacket.MAX_CHUNK_BYTES) {
            return;
        }

        UUID playerId = player.getUUID();
        long nowMs = System.currentTimeMillis();
        PendingUpload upload = PENDING.computeIfAbsent(playerId, ignored -> new PendingUpload());

        byte[] assembledWav = null;
        synchronized (upload) {
            if (upload.queryId != pkt.queryId() || (nowMs - upload.startedAtMs) > ASSEMBLY_TTL_MS) {
                upload.queryId = pkt.queryId();
                upload.totalChunks = totalChunks;
                upload.accumulatedBytes = 0;
                upload.startedAtMs = nowMs;
                upload.chunks.clear();
            }
            if (!upload.chunks.containsKey(idx)) {
                if (upload.accumulatedBytes + chunk.length > MAX_TOTAL_WAV_BYTES) {
                    upload.chunks.clear();
                    upload.accumulatedBytes = 0;
                    OracleChatFormatter.sendError(player, "Voice clip exceeded the maximum allowed upload size.");
                    OracleNetwork.sendToPlayerIfPresent(player, new VerityStatePacket(VerityStatePacket.Action.IDLE, 0, "", false, "happy"));
                    return;
                }
                upload.chunks.put(idx, chunk);
                upload.accumulatedBytes += chunk.length;
            }
            if (upload.chunks.size() >= upload.totalChunks) {
                ByteArrayOutputStream out = new ByteArrayOutputStream(upload.accumulatedBytes);
                for (int i = 0; i < upload.totalChunks; i++) {
                    byte[] part = upload.chunks.get(i);
                    if (part == null) {
                        return;
                    }
                    out.write(part, 0, part.length);
                }
                assembledWav = out.toByteArray();
                upload.chunks.clear();
                upload.accumulatedBytes = 0;
                upload.queryId = -1;
            }
        }

        if (assembledWav != null) {
            processCompleteVoiceQuery(player, assembledWav);
        }
    }

    private static void processCompleteVoiceQuery(ServerPlayer player, byte[] wavBytes) {
        ConversationMemory mem = memory;
        OracleHttpClient client = httpClient;
        if (mem == null || client == null) {
            return;
        }

        if (!OracleConfig.SERVER.enabled.get()) {
            OracleNetwork.sendToPlayerIfPresent(player, new VerityStatePacket(VerityStatePacket.Action.IDLE, 0, "", false, "happy"));
            OracleChatFormatter.sendError(player, "Verity is currently disabled in synota_oracle-server.toml.");
            return;
        }

        int reqPerm = OracleConfig.SERVER.permissionLevel.get();
        if (!player.hasPermissions(reqPerm)) {
            OracleNetwork.sendToPlayerIfPresent(player, new VerityStatePacket(VerityStatePacket.Action.IDLE, 0, "", false, "happy"));
            OracleChatFormatter.sendError(player, "You do not have permission to query Verity.");
            return;
        }

        if (wavBytes.length < 44 || wavBytes.length > MAX_TOTAL_WAV_BYTES) {
            OracleNetwork.sendToPlayerIfPresent(player, new VerityStatePacket(VerityStatePacket.Action.IDLE, 0, "", false, "happy"));
            OracleChatFormatter.sendError(player, "Voice clip was empty or invalid — hold the Talk to Verity key while speaking.");
            return;
        }

        OracleConfig.ResolvedBackend backend = OracleConfig.resolveBackend();
        if (!backend.isReady()) {
            OracleNetwork.sendToPlayerIfPresent(player, new VerityStatePacket(VerityStatePacket.Action.IDLE, 0, "", false, "happy"));
            String setupHint = player.hasPermissions(OP_PERMISSION_LEVEL)
                    ? "Run /oracle setkey <apiKey> or configure SYNOTA_ORACLE_SIDECAR_URL."
                    : "Ask a server admin to configure Verity's AI backend.";
            OracleChatFormatter.sendError(player, "Verity's AI backend isn't configured yet for " + backend.endpointHost() + ". " + setupHint);
            return;
        }

        UUID playerId = player.getUUID();
        long nowMs = System.currentTimeMillis();
        boolean bypassCooldown = player.hasPermissions(OP_PERMISSION_LEVEL) || VerityAdminManager.isVerityAdmin(player);
        ConversationMemory.RequestSlotResult slot = mem.tryAcquireSlot(playerId, nowMs, bypassCooldown);
        if (!slot.allowed()) {
            OracleNetwork.sendToPlayerIfPresent(player, new VerityStatePacket(VerityStatePacket.Action.IDLE, 0, "", false, "happy"));
            OracleChatFormatter.sendError(player, slot.rejectReason());
            return;
        }

        WorldContextSnapshot snapshot;
        try {
            snapshot = WorldContextCollector.capture(player);
        } catch (Exception ex) {
            mem.releaseSlot(playerId, true);
            SynotaOracle.LOGGER.error("[Verity PTT] Failed to capture world context for {}", player.getGameProfile().getName(), ex);
            OracleNetwork.sendToPlayerIfPresent(player, new VerityStatePacket(VerityStatePacket.Action.IDLE, 0, "", false, "happy"));
            OracleChatFormatter.sendError(player, "Failed to inspect world context. Check server logs.");
            return;
        }

        int streamId = STREAM_ID_GEN.getAndIncrement();
        boolean clientCanPlayAudio = OracleNetwork.hasClientMod(player);
        OracleConfig.ResolvedTts tts = OracleConfig.resolveTts(backend);
        List<ConversationMemory.Turn> history = mem.snapshotHistory(playerId, nowMs);

        // Set 3D Verity face to "curious" while transcribing & thinking
        VerityEntity activeVerity = VerityCompanionManager.findActiveVerity(player);
        if (activeVerity != null) {
            activeVerity.setExpression("curious");
        }
        OracleNetwork.sendToPlayerIfPresent(
                player,
                new VerityStatePacket(VerityStatePacket.Action.THINKING, streamId, "Transcribing...", false, "curious")
        );

        MinecraftServer server = player.getServer();
        if (server == null) {
            mem.releaseSlot(playerId, true);
            return;
        }

        client.askAudioAsync(backend, tts, clientCanPlayAudio, wavBytes, snapshot, history).whenComplete((audioResp, throwable) -> {
            long finishedMs = System.currentTimeMillis();
            if (throwable != null || audioResp == null || audioResp.response() == null) {
                mem.releaseSlot(playerId, true);
                SynotaOracle.LOGGER.warn("[Verity PTT] Unexpected async failure", throwable);
                server.execute(() -> {
                    ServerPlayer online = server.getPlayerList().getPlayer(playerId);
                    if (online != null && !online.hasDisconnected()) {
                        VerityEntity ve = VerityCompanionManager.findActiveVerity(online);
                        if (ve != null) {
                            ve.setExpression("happy");
                        }
                        OracleNetwork.sendToPlayerIfPresent(online, new VerityStatePacket(VerityStatePacket.Action.IDLE, streamId, "", false, "happy"));
                        OracleChatFormatter.sendError(online, "Voice query failed unexpectedly — check server logs.");
                    }
                });
                return;
            }

            OracleHttpClient.OracleResponse response = audioResp.response();
            String transcript = audioResp.transcript() == null ? "" : audioResp.transcript().trim();

            if (response.success()) {
                mem.recordExchange(playerId, transcript.isEmpty() ? "(voice question)" : transcript, response.answer(), finishedMs);
                mem.releaseSlot(playerId, false);
                server.execute(() -> {
                    ServerPlayer online = server.getPlayerList().getPlayer(playerId);
                    if (online != null && !online.hasDisconnected()) {
                        if (!transcript.isEmpty()) {
                            VerityPlayerData.evaluateMessageKarma(online, transcript);
                            OracleChatFormatter.sendVoiceTranscriptEcho(online, transcript);
                        }
                        OracleCommands.applyCompanionActions(online, response.actions());
                        List<VerityAdminExecutor.ActionReceipt> adminReceipts =
                                VerityAdminExecutor.executeAdminActions(online, response.actions());

                        VerityEntity ve = VerityCompanionManager.findActiveVerity(online);
                        if (ve != null) {
                            ve.setExpression(response.expression());
                            int talkTicks = response.hasAudio()
                                    ? Math.max(25, (int) Math.ceil((response.audioUlaw16k().length / (double) Math.max(8000, response.audioSampleRate())) * 20.0))
                                    : Math.max(40, Math.min(160, 25 + response.answer().length() / 2));
                            ve.startTalking(talkTicks);
                        }

                        OracleChatFormatter.sendAnswer(online, snapshot, response, mem);
                        if (!adminReceipts.isEmpty()) {
                            OracleChatFormatter.sendAdminActionReceipts(online, adminReceipts);
                        }
                        if (!response.hasAudio() && response.ttsError() != null && !response.ttsError().isBlank()) {
                            SynotaOracle.LOGGER.warn("[Verity TTS] Voice unavailable for {}: {}", online.getGameProfile().getName(), response.ttsError());
                        }
                        String subtitle = response.spokenText().isBlank() ? response.answer() : response.spokenText();
                        OracleNetwork.sendToPlayerIfPresent(
                                online,
                                new VerityStatePacket(VerityStatePacket.Action.SPEAKING_TEXT, streamId, subtitle, response.hasAudio(), response.expression())
                        );
                        if (response.hasAudio()) {
                            OracleNetwork.sendAudioToPlayer(online, streamId, response.audioUlaw16k(), response.audioSampleRate());
                        }
                    }
                });
            } else {
                mem.releaseSlot(playerId, response.refundCooldown());
                server.execute(() -> {
                    ServerPlayer online = server.getPlayerList().getPlayer(playerId);
                    if (online != null && !online.hasDisconnected()) {
                        VerityEntity ve = VerityCompanionManager.findActiveVerity(online);
                        if (ve != null) {
                            ve.setExpression("happy");
                        }
                        OracleNetwork.sendToPlayerIfPresent(online, new VerityStatePacket(VerityStatePacket.Action.IDLE, streamId, "", false, "happy"));
                        OracleChatFormatter.sendError(online, response.errorMessage());
                    }
                });
            }
        });
    }
}
