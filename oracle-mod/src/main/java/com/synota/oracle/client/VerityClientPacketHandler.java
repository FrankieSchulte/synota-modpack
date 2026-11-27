package com.synota.oracle.client;

import com.synota.oracle.SynotaOracle;
import com.synota.oracle.network.VerityAudioChunkPacket;
import com.synota.oracle.network.VerityStatePacket;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Pure client-side packet handler and logout cleanup for Verity.
 */
@Mod.EventBusSubscriber(modid = SynotaOracle.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class VerityClientPacketHandler {
    private VerityClientPacketHandler() {}

    public static void handleState(VerityStatePacket pkt) {
        switch (pkt.action()) {
            case THINKING -> VerityClientState.onThinking(pkt.streamId(), pkt.subtitle());
            case SPEAKING_TEXT -> VerityClientState.onSpeakingText(pkt.streamId(), pkt.subtitle(), pkt.expectsAudio());
            case IDLE -> VerityClientState.onIdle();
            case STOP_AUDIO -> VerityClientState.onStopAudio();
            case TOGGLE_MUTE -> {
                boolean nowMuted = VerityClientState.toggleMute();
                Minecraft mc = Minecraft.getInstance();
                if (mc.player != null) {
                    mc.player.displayClientMessage(
                            Component.literal("☺ ").withStyle(ChatFormatting.YELLOW, ChatFormatting.BOLD)
                                    .append(Component.literal("Verity voice ").withStyle(ChatFormatting.GOLD))
                                    .append(Component.literal(nowMuted ? "MUTED" : "UNMUTED")
                                            .withStyle(nowMuted ? ChatFormatting.RED : ChatFormatting.GREEN, ChatFormatting.BOLD)),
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

    @SubscribeEvent
    public static void onClientLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        VerityClientState.resetOnDisconnect();
    }
}
