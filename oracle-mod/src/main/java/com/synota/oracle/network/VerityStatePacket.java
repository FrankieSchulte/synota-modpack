package com.synota.oracle.network;

import com.synota.oracle.SynotaOracle;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * Lightweight S2C NeoForge 1.21.1 payload controlling Verity's 3D sphere expression, HUD fallback &amp; voice playback state.
 */
public final class VerityStatePacket implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<VerityStatePacket> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(SynotaOracle.MOD_ID, "verity_state"));

    public static final StreamCodec<FriendlyByteBuf, VerityStatePacket> STREAM_CODEC =
            StreamCodec.ofMember(VerityStatePacket::write, VerityStatePacket::decode);

    public enum Action {
        THINKING,
        SPEAKING_TEXT,
        IDLE,
        STOP_AUDIO,
        TOGGLE_MUTE
    }

    private final Action action;
    private final int streamId;
    private final String subtitle;
    private final boolean expectsAudio;
    private final String expression;

    public VerityStatePacket(Action action, int streamId, String subtitle, boolean expectsAudio) {
        this(action, streamId, subtitle, expectsAudio, "happy");
    }

    public VerityStatePacket(Action action, int streamId, String subtitle, boolean expectsAudio, String expression) {
        this.action = action;
        this.streamId = streamId;
        this.subtitle = subtitle == null ? "" : (subtitle.length() > 320 ? subtitle.substring(0, 320) + "..." : subtitle);
        this.expectsAudio = expectsAudio;
        this.expression = (expression == null || expression.isBlank()) ? "happy" : expression;
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public Action action() {
        return action;
    }

    public int streamId() {
        return streamId;
    }

    public String subtitle() {
        return subtitle;
    }

    public boolean expectsAudio() {
        return expectsAudio;
    }

    public String expression() {
        return expression;
    }

    private void write(FriendlyByteBuf buf) {
        buf.writeEnum(this.action);
        buf.writeVarInt(this.streamId);
        buf.writeUtf(this.subtitle, 340);
        buf.writeBoolean(this.expectsAudio);
        buf.writeUtf(this.expression, 32);
    }

    public static VerityStatePacket decode(FriendlyByteBuf buf) {
        Action action = buf.readEnum(Action.class);
        int streamId = buf.readVarInt();
        String subtitle = buf.readUtf(340);
        boolean expectsAudio = buf.readBoolean();
        String expression = buf.isReadable() ? buf.readUtf(32) : "neutral";
        return new VerityStatePacket(action, streamId, subtitle, expectsAudio, expression);
    }
}
