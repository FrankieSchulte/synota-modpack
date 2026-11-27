package com.synota.oracle.network;

import com.synota.oracle.client.VerityClientPacketHandler;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/**
 * Lightweight S2C state packet controlling Verity's animated yellow smiley HUD & voice playback state.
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

    public VerityStatePacket(Action action, int streamId, String subtitle, boolean expectsAudio) {
        this.action = action;
        this.streamId = streamId;
        this.subtitle = subtitle == null ? "" : (subtitle.length() > 320 ? subtitle.substring(0, 320) + "..." : subtitle);
        this.expectsAudio = expectsAudio;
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

    public static void encode(VerityStatePacket pkt, FriendlyByteBuf buf) {
        buf.writeEnum(pkt.action);
        buf.writeVarInt(pkt.streamId);
        buf.writeUtf(pkt.subtitle, 340);
        buf.writeBoolean(pkt.expectsAudio);
    }

    public static VerityStatePacket decode(FriendlyByteBuf buf) {
        Action action = buf.readEnum(Action.class);
        int streamId = buf.readVarInt();
        String subtitle = buf.readUtf(340);
        boolean expectsAudio = buf.readBoolean();
        return new VerityStatePacket(action, streamId, subtitle, expectsAudio);
    }

    public static void handle(VerityStatePacket pkt, Supplier<NetworkEvent.Context> ctxSupplier) {
        NetworkEvent.Context ctx = ctxSupplier.get();
        ctx.enqueueWork(() ->
                DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> VerityClientPacketHandler.handleState(pkt))
        );
        ctx.setPacketHandled(true);
    }
}
