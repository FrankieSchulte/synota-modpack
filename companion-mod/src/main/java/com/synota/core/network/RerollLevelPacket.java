package com.synota.core.network;

import com.synota.core.skills.SkillCategory;
import com.synota.core.skills.SkillCombatHandler;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/**
 * Sent by the client when clicking [Reroll] on a past level inside the Combat Mastery Level History.
 */
public record RerollLevelPacket(SkillCategory category, int level) {
    public static void encode(RerollLevelPacket msg, FriendlyByteBuf buf) {
        buf.writeVarInt(msg.category.ordinal());
        buf.writeVarInt(msg.level);
    }

    public static RerollLevelPacket decode(FriendlyByteBuf buf) {
        return new RerollLevelPacket(SkillCategory.byOrdinal(buf.readVarInt()), buf.readVarInt());
    }

    public static void handle(RerollLevelPacket msg, Supplier<NetworkEvent.Context> ctxSupplier) {
        NetworkEvent.Context ctx = ctxSupplier.get();
        ctx.enqueueWork(() -> {
            ServerPlayer sp = ctx.getSender();
            if (sp != null) {
                SkillCombatHandler.handleRerollLevel(sp, msg.category, msg.level);
            }
        });
        ctx.setPacketHandled(true);
    }
}
