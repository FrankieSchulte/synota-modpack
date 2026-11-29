package com.synota.mario64.network;

import com.synota.mario64.client.ClientPacketBridge;
import com.synota.mario64.dimension.Sm64Dimension;
import com.synota.mario64.dimension.Sm64SavedData;
import com.synota.mario64.dimension.Sm64StageRegistry;
import com.synota.mario64.dimension.Sm64Stars;
import com.synota.mario64.dimension.Sm64StructurePlacer;
import com.synota.mario64.dimension.Sm64Warper;
import com.synota.mario64.registry.ModSounds;
import net.minecraft.ChatFormatting;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/**
 * Bidirectional Course Star Select, Act Entry, Pause EXIT COURSE, Star/Death Exit Cutscene,
 * Cannon Hatch Unlock, Toad Secret Star, Wing Cap & Teleport SFX packet!
 */
public record Sm64ActSelectPacket(byte action, int actIndex, String courseId) {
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
    public static final byte C2S_EXIT_COURSE_PAUSE = 13;
    public static final byte C2S_UNLOCK_COURSE_CANNONS = 14;
    public static final byte C2S_TOAD_TALK = 15;
    public static final byte C2S_CANCEL_STAR_SELECT = 16;

    public Sm64ActSelectPacket(byte action, int actIndex) {
        this(action, actIndex, "bob");
    }

    public static void encode(Sm64ActSelectPacket msg, FriendlyByteBuf buf) {
        buf.writeByte(msg.action);
        buf.writeVarInt(msg.actIndex);
        buf.writeUtf(msg.courseId == null ? "" : msg.courseId, 32);
    }

    public static Sm64ActSelectPacket decode(FriendlyByteBuf buf) {
        return new Sm64ActSelectPacket(buf.readByte(), buf.readVarInt(), buf.readUtf(32));
    }

    public static void handle(Sm64ActSelectPacket msg, Supplier<NetworkEvent.Context> ctxSupplier) {
        NetworkEvent.Context ctx = ctxSupplier.get();
        if (msg.action < 10) {
            ctx.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientPacketBridge.handleActSelect(msg)));
        } else {
            ctx.enqueueWork(() -> {
                ServerPlayer player = ctx.getSender();
                if (player == null || !(player.level() instanceof ServerLevel sl)) {
                    return;
                }
                if (msg.action == C2S_ENTER_COURSE_ACT) {
                    String cid = (msg.courseId == null || msg.courseId.isEmpty()) ? "bob" : msg.courseId;
                    Sm64Warper.enterCourseAct(player, cid, Math.max(1, msg.actIndex));
                } else if (msg.action == C2S_EXIT_COURSE_AFTER_STAR) {
                    if (Sm64Dimension.isMushroomKingdom(sl)) {
                        Sm64Warper.exitCurrentCourse(player, true);
                    }
                } else if (msg.action == C2S_EXIT_COURSE_PAUSE) {
                    if (Sm64Dimension.isMushroomKingdom(sl)) {
                        Sm64Warper.exitCurrentCourse(player, false);
                    }
                } else if (msg.action == C2S_MARIO_DIED_EXIT) {
                    if (Sm64Dimension.isMushroomKingdom(sl)) {
                        player.setHealth(player.getMaxHealth());
                        Sm64StageRegistry.StageDef stage = Sm64StageRegistry.detectStage(player.position());
                        if (stage.isCourse()) {
                            Sm64Warper.exitCurrentCourse(player, false);
                        } else {
                            Sm64Warper.warpToZone(player, Sm64Dimension.Zone.COURTYARD, Sm64TransitionPacket.PIPE_CIRCLE);
                        }
                    }
                } else if (msg.action == C2S_UNLOCK_COURSE_CANNONS) {
                    if (Sm64Dimension.isMushroomKingdom(sl)) {
                        Sm64SavedData data = Sm64SavedData.get(sl);
                        String cid = (msg.courseId == null || msg.courseId.isEmpty()) ? "bob" : msg.courseId;
                        if (data.unlockCourseCannons(cid)) {
                            sl.playSound(null, player.blockPosition(), ModSounds.STAR_DOOR_CHIME.get(), SoundSource.PLAYERS, 1.1f, 1.2f);
                            for (ServerPlayer sp : sl.players()) {
                                sp.displayClientMessage(
                                        Component.literal("★ Bob-omb Buddy opened all Cannons in Bob-omb Battlefield!")
                                                .withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD),
                                        true
                                );
                            }
                            Sm64Warper.syncHudToAll(sl);
                        }
                    }
                } else if (msg.action == C2S_TOAD_TALK) {
                    if (Sm64Dimension.isMushroomKingdom(sl)) {
                        Sm64SavedData data = Sm64SavedData.get(sl);
                        // Talking to Lobby Toad #2 (index 1) once you have >= 3 Stars spawns Toad's Castle Secret Star!
                        if (msg.actIndex == 1 && data.getServerStars().size() >= 3 && !data.hasStar(player.getUUID(), Sm64Stars.TOAD_LOBBY_SECRET.id)) {
                            Sm64StructurePlacer.spawnPowerStar(sl, Sm64Stars.TOAD_LOBBY_SECRET, player.position().add(0.0, 1.85, 0.0));
                            sl.playSound(null, player.blockPosition(), ModSounds.STAR_SPAWN.get(), SoundSource.MASTER, 1.2f, 1.0f);
                            player.sendSystemMessage(
                                    Component.literal("★ Toad gifted you a hidden Castle Secret Power Star!")
                                            .withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD)
                            );
                        }
                    }
                } else if (msg.action == C2S_CANCEL_STAR_SELECT) {
                    if (Sm64Dimension.isMushroomKingdom(sl)) {
                        Sm64Warper.stepAwayFromPainting(player, msg.courseId());
                    }
                }
            });
        }
        ctx.setPacketHandled(true);
    }
}
