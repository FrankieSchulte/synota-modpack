package com.synota.mario64.network;

import com.synota.mario64.client.ClientPacketBridge;
import com.synota.mario64.dimension.Sm64Dimension;
import com.synota.mario64.dimension.Sm64Warper;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/**
 * Bidirectional Course 1 Star Select, Star Exit Cutscene, Intro Cutscene, and SM64 Death Respawn packet!
 */
public record Sm64ActSelectPacket(byte action, int actIndex) {
    // S2C actions
    public static final byte S2C_OPEN_STAR_SELECT = 1;
    public static final byte S2C_PLAY_INTRO_CUTSCENE = 2;
    public static final byte S2C_PLAY_PAINTING_EXIT = 3;
    public static final byte S2C_PLAY_CHAIN_CHOMP_CUTSCENE = 4;
    public static final byte S2C_ACTIVATE_WING_CAP = 5;
    public static final byte S2C_PLAY_TELEPORT_SFX = 6;

    // C2S actions
    public static final byte C2S_ENTER_COURSE_ACT = 10;
    public static final byte C2S_EXIT_COURSE_AFTER_STAR = 11;
    public static final byte C2S_MARIO_DIED_EXIT = 12;

    public static void encode(Sm64ActSelectPacket msg, FriendlyByteBuf buf) {
        buf.writeByte(msg.action);
        buf.writeVarInt(msg.actIndex);
    }

    public static Sm64ActSelectPacket decode(FriendlyByteBuf buf) {
        return new Sm64ActSelectPacket(buf.readByte(), buf.readVarInt());
    }

    public static void handle(Sm64ActSelectPacket msg, Supplier<NetworkEvent.Context> ctxSupplier) {
        NetworkEvent.Context ctx = ctxSupplier.get();
        if (msg.action < 10) {
            ctx.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientPacketBridge.handleActSelect(msg)));
        } else {
            ctx.enqueueWork(() -> {
                ServerPlayer player = ctx.getSender();
                if (player == null) {
                    return;
                }
                if (msg.action == C2S_ENTER_COURSE_ACT) {
                    Sm64Warper.warpToZone(player, Sm64Dimension.Zone.BOBOMB, Sm64TransitionPacket.PAINTING_SPLASH);
                } else if (msg.action == C2S_EXIT_COURSE_AFTER_STAR) {
                    if (Sm64Dimension.isMushroomKingdom(player.level())
                            && Sm64Dimension.detectZone(player.getZ()) == Sm64Dimension.Zone.BOBOMB) {
                        Sm64Warper.warpToLobbyPaintingExit(player, true);
                    }
                } else if (msg.action == C2S_MARIO_DIED_EXIT) {
                    if (Sm64Dimension.isMushroomKingdom(player.level())) {
                        player.setHealth(player.getMaxHealth());
                        Sm64Dimension.Zone zone = Sm64Dimension.detectZone(player.getZ());
                        if (zone == Sm64Dimension.Zone.BOBOMB) {
                            Sm64Warper.warpToLobbyPaintingExit(player, false);
                        } else {
                            Sm64Warper.warpToZone(player, Sm64Dimension.Zone.COURTYARD, Sm64TransitionPacket.PIPE_CIRCLE);
                        }
                    }
                }
            });
        }
        ctx.setPacketHandled(true);
    }
}
