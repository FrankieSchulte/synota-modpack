package com.synota.oracle.compat.voicechat;

import com.synota.oracle.client.VerityVoiceRecorder;
import de.maxhenkel.voicechat.api.VoicechatClientApi;
import de.maxhenkel.voicechat.api.events.ClientSoundEvent;
import de.maxhenkel.voicechat.api.events.ClientVoicechatConnectionEvent;
import de.maxhenkel.voicechat.api.events.EventRegistration;
import de.maxhenkel.voicechat.api.events.MicrophoneMuteEvent;
import de.maxhenkel.voicechat.api.events.VoicechatDisableEvent;

/**
 * Client-only Simple Voice Chat event bridge, kept in a separate class from {@link VerityVoicechatPlugin}
 * so dedicated servers never resolve client-only classes (such as {@code Minecraft}).
 */
final class VerityVoicechatClientBridge {
    private VerityVoicechatClientBridge() {}

    static void onInitialize() {
        VerityVoiceRecorder.onSvcPluginInitialized();
    }

    static void registerClientEvents(EventRegistration registration) {
        registration.registerEvent(ClientVoicechatConnectionEvent.class, VerityVoicechatClientBridge::onClientConnection);
        registration.registerEvent(MicrophoneMuteEvent.class, VerityVoicechatClientBridge::onMicrophoneMute);
        registration.registerEvent(VoicechatDisableEvent.class, VerityVoicechatClientBridge::onVoicechatDisable);
        // Priority 100 runs ahead of lower-priority proximity / Voice Chat Interaction listeners
        registration.registerEvent(ClientSoundEvent.class, VerityVoicechatClientBridge::onClientSound, 100);
    }

    private static void onClientConnection(ClientVoicechatConnectionEvent event) {
        VoicechatClientApi clientApi = event.getVoicechat();
        boolean muted = clientApi != null && clientApi.isMuted();
        boolean disabled = clientApi != null && clientApi.isDisabled();
        VerityVoiceRecorder.onSvcConnectionChanged(event.isConnected(), muted, disabled);
    }

    private static void onMicrophoneMute(MicrophoneMuteEvent event) {
        VerityVoiceRecorder.onSvcMuteChanged(event.isDisabled());
    }

    private static void onVoicechatDisable(VoicechatDisableEvent event) {
        VerityVoiceRecorder.onSvcDisabledChanged(event.isDisabled());
    }

    private static void onClientSound(ClientSoundEvent event) {
        VoicechatClientApi clientApi = event.getVoicechat();
        if (clientApi != null) {
            VerityVoiceRecorder.onSvcMuteChanged(clientApi.isMuted());
            VerityVoiceRecorder.onSvcDisabledChanged(clientApi.isDisabled());
        }
        if (!VerityVoiceRecorder.isCapturing()) {
            return;
        }

        short[] rawAudio = event.getRawAudio();
        if (rawAudio != null && rawAudio.length > 0) {
            VerityVoiceRecorder.acceptSvcPcmFrame(rawAudio);
        }

        if (VerityVoiceRecorder.shouldMuteNormalVoice()) {
            // Suppress proximity broadcast & Voice Chat Interaction Sculk/Warden triggers
            if (!event.cancel() && rawAudio != null) {
                event.setRawAudio(new short[rawAudio.length]);
            }
        }
    }
}
