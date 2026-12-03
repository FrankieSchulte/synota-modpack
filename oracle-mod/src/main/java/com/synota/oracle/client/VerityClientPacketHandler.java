package com.synota.oracle.client;

import com.synota.oracle.SynotaOracle;
import com.synota.oracle.entity.VerityEntity;
import com.synota.oracle.network.OracleNetwork;
import com.synota.oracle.network.VerityAudioChunkPacket;
import com.synota.oracle.network.VerityStatePacket;
import com.synota.oracle.network.VerityVoiceQueryPacket;
import com.synota.oracle.registry.VerityRegistry;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.joml.Vector3f;

import java.util.List;
import java.util.UUID;

/**
 * Pure client-side packet handler, logout cleanup, and per-tick 3D spatial / muffled-bag audio tracker.
 */
@EventBusSubscriber(modid = SynotaOracle.MOD_ID, value = Dist.CLIENT)
public final class VerityClientPacketHandler {
    private static final double SPATIAL_MAX_RANGE = 40.0;
    private static final double HUD_AUTOHIDE_RANGE = 32.0;

    private VerityClientPacketHandler() {}

    public static void handleState(VerityStatePacket pkt) {
        switch (pkt.action()) {
            case THINKING -> VerityClientState.onThinking(pkt.streamId(), pkt.subtitle());
            case SPEAKING_TEXT -> VerityClientState.onSpeakingText(
                    pkt.streamId(), pkt.subtitle(), pkt.expectsAudio(), pkt.expression()
            );
            case IDLE -> VerityClientState.onIdle();
            case STOP_AUDIO -> VerityClientState.onStopAudio();
            case TOGGLE_MUTE -> {
                boolean nowMuted = VerityClientState.toggleMute();
                Minecraft mc = Minecraft.getInstance();
                if (mc.player != null) {
                    mc.player.displayClientMessage(
                            Component.literal("[Verity] ").withStyle(ChatFormatting.YELLOW)
                                    .append(Component.literal("Voice ").withStyle(ChatFormatting.GRAY))
                                    .append(Component.literal(nowMuted ? "muted" : "unmuted")
                                            .withStyle(nowMuted ? ChatFormatting.RED : ChatFormatting.GREEN)),
                            false
                    );
                }
            }
        }
    }

    public static void handleAudioChunk(VerityAudioChunkPacket pkt) {
        VerityClientState.onAudioChunk(
                pkt.streamId(),
                pkt.chunkIndex(),
                pkt.totalChunks(),
                pkt.sampleRate(),
                pkt.ulawData()
        );
    }

    /**
     * Client-side chunked sender for optional C2S Push-to-Talk WAV queries.
     */
    public static boolean sendVoiceQueryChunks(int queryId, byte[] wav16k, int sampleRate) {
        Minecraft mc = Minecraft.getInstance();
        ClientPacketListener conn = mc.getConnection();
        if (conn == null || wav16k == null || wav16k.length == 0) {
            return false;
        }
        try {
            if (!conn.hasChannel(VerityVoiceQueryPacket.TYPE)) {
                return false;
            }
        } catch (Throwable ignored) {
            return false;
        }

        int chunkSize = OracleNetwork.AUDIO_CHUNK_SIZE;
        int totalChunks = (wav16k.length + chunkSize - 1) / chunkSize;
        if (totalChunks <= 0 || totalChunks > 30) {
            return false;
        }
        for (int idx = 0; idx < totalChunks; idx++) {
            int offset = idx * chunkSize;
            int len = Math.min(chunkSize, wav16k.length - offset);
            byte[] slice = new byte[len];
            System.arraycopy(wav16k, offset, slice, 0, len);
            PacketDistributor.sendToServer(
                    new VerityVoiceQueryPacket(queryId, idx, totalChunks, sampleRate, slice)
            );
        }
        return true;
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        VerityVoiceRecorder.tick(mc);
        Player player = mc.player;
        if (player == null || mc.level == null) {
            VerityClientState.updateSpatialAudioState(VerityClientState.SpatialAudioState.CENTER_CLEAR);
            return;
        }

        VerityEntity nearestOwned = findNearestOwnedVerity(mc, player);
        if (nearestOwned != null) {
            Camera cam = mc.gameRenderer.getMainCamera();
            Vec3 camPos = cam.getPosition();
            Vec3 verityPos = nearestOwned.getEyePosition();
            Vec3 delta = verityPos.subtract(camPos);
            double dist = delta.length();

            boolean hudHideNearby = dist <= HUD_AUTOHIDE_RANGE;
            float atten;
            if (dist <= 3.0) {
                atten = 1.0f;
            } else {
                atten = (float) Math.max(0.08, 1.0 / (1.0 + 0.14 * (dist - 3.0)));
            }

            float pan = 0.0f;
            if (dist > 0.25) {
                Vec3 dir = delta.scale(1.0 / dist);
                Vector3f leftVec = cam.getLeftVector();
                // Negate left vector -> camera right vector (+1 = full right, -1 = full left)
                double dotRight = dir.x * (-leftVec.x()) + dir.y * (-leftVec.y()) + dir.z * (-leftVec.z());
                pan = Mth.clamp((float) dotRight, -0.88f, 0.88f);
            }

            VerityClientState.updateSpatialAudioState(
                    new VerityClientState.SpatialAudioState(hudHideNearby, false, atten, pan)
            );
            return;
        }

        // No 3D Verity in world -> check if Verity Orb is held vs tucked inside inventory bag
        boolean holdingOrb = player.getMainHandItem().is(VerityRegistry.VERITY_ORB.get())
                || player.getOffhandItem().is(VerityRegistry.VERITY_ORB.get());
        if (holdingOrb) {
            VerityClientState.updateSpatialAudioState(
                    new VerityClientState.SpatialAudioState(false, false, 0.95f, 0.0f)
            );
            return;
        }

        boolean inBag = false;
        var inv = player.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            if (inv.getItem(i).is(VerityRegistry.VERITY_ORB.get())) {
                inBag = true;
                break;
            }
        }
        if (inBag) {
            VerityClientState.updateSpatialAudioState(
                    new VerityClientState.SpatialAudioState(false, true, 0.58f, 0.0f)
            );
        } else {
            VerityClientState.updateSpatialAudioState(VerityClientState.SpatialAudioState.CENTER_CLEAR);
        }
    }

    private static VerityEntity findNearestOwnedVerity(Minecraft mc, Player player) {
        AABB box = player.getBoundingBox().inflate(SPATIAL_MAX_RANGE);
        List<VerityEntity> entities = mc.level.getEntitiesOfClass(VerityEntity.class, box, VerityEntity::isAlive);
        if (entities.isEmpty()) {
            return null;
        }
        UUID localId = player.getUUID();
        VerityEntity bestOwned = null;
        double bestOwnedDist = Double.MAX_VALUE;
        for (VerityEntity ve : entities) {
            if (ve.getOwnerUuid().map(localId::equals).orElse(false)) {
                double d = ve.distanceToSqr(player);
                if (d < bestOwnedDist) {
                    bestOwnedDist = d;
                    bestOwned = ve;
                }
            }
        }
        return bestOwned;
    }

    @SubscribeEvent
    public static void onClientLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        VerityVoiceRecorder.resetOnDisconnect();
        VerityClientState.resetOnDisconnect();
    }
}
