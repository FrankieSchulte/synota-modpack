package com.synota.core.network;

import com.synota.core.skills.SkillCombatHandler;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public record PickSkillOfferPacket(int draftIndex, int choiceIndex) {
    public static void encode(PickSkillOfferPacket msg, FriendlyByteBuf buf) {
        buf.writeVarInt(msg.draftIndex);
        buf.writeVarInt(msg.choiceIndex);
    }

    public static PickSkillOfferPacket decode(FriendlyByteBuf buf) {
        return new PickSkillOfferPacket(buf.readVarInt(), buf.readVarInt());
    }

    public static void handle(PickSkillOfferPacket msg, Supplier<NetworkEvent.Context> ctxSupplier) {
        NetworkEvent.Context ctx = ctxSupplier.get();
        ctx.enqueueWork(() -> {
            ServerPlayer sp = ctx.getSender();
            if (sp != null) {
                SkillCombatHandler.handlePickOffer(sp, msg.draftIndex, msg.choiceIndex);
            }
        });
        ctx.setPacketHandled(true);
    }
}
