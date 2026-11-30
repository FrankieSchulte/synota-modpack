package com.synota.core.network;

import com.synota.core.skills.SkillActiveExecutor;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public record TriggerActiveSkillPacket(int slot) {
    public static void encode(TriggerActiveSkillPacket msg, FriendlyByteBuf buf) {
        buf.writeVarInt(msg.slot);
    }

    public static TriggerActiveSkillPacket decode(FriendlyByteBuf buf) {
        return new TriggerActiveSkillPacket(buf.readVarInt());
    }

    public static void handle(TriggerActiveSkillPacket msg, Supplier<NetworkEvent.Context> ctxSupplier) {
        NetworkEvent.Context ctx = ctxSupplier.get();
        ctx.enqueueWork(() -> {
            ServerPlayer sp = ctx.getSender();
            if (sp != null) {
                SkillActiveExecutor.triggerSlot(sp, msg.slot);
            }
        });
        ctx.setPacketHandled(true);
    }
}
