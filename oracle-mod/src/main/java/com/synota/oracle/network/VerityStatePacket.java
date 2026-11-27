package com.synota.oracle.network;

import com.synota.oracle.client.VerityClientPacketHandler;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/**
 * Lightweight S2C state packet controlling Verity's 3D sphere expression, HUD fallback &amp; voice playback state.
 */
public final class VerityStatePacket {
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
        this(action, streamId, subtitle, expectsAudio, "neutral");
    }

    public VerityStatePacket(Action action, int streamId, String subtitle, boolean expectsAudio, String expression) {
        this.action = action;
        this.streamId = streamId;
        this.subtitle = subtitle == null ? "" : (subtitle.length() > 320 ? subtitle.substring(0, 320) + "..." : subtitle);
        this.expectsAudio = expectsAudio;
        this.expression = (expression == null || expression.isBlank()) ? "neutral" : expression;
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

    public static void encode(VerityStatePacket pkt, FriendlyByteBuf buf) {
        buf.writeEnum(pkt.action);
        buf.writeVarInt(pkt.streamId);
        buf.writeUtf(pkt.subtitle, 340);
        buf.writeBoolean(pkt.expectsAudio);
        buf.writeUtf(pkt.expression, 32);
    }

    public static VerityStatePacket decode(FriendlyByteBuf buf) {
        Action action = buf.readEnum(Action.class);
        int streamId = buf.readVarInt();
        String subtitle = buf.readUtf(340);
        boolean expectsAudio = buf.readBoolean();
        String expression = buf.isReadable() ? buf.readUtf(32) : "neutral";
        return new VerityStatePacket(action, streamId, subtitle, expectsAudio, expression);
    }

    public static void handle(VerityStatePacket pkt, Supplier<NetworkEvent.Context> ctxSupplier) {
        NetworkEvent.Context ctx = ctxSupplier.get();
        ctx.enqueueWork(() ->
                DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> VerityClientPacketHandler.handleState(pkt))
        );
        ctx.setPacketHandled(true);
    }
}
