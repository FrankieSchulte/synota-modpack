package com.synota.core.network;

import com.synota.core.skills.SkillCombatHandler;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public record EquipActiveSkillPacket(int slot, String perkId) {
    public static void encode(EquipActiveSkillPacket msg, FriendlyByteBuf buf) {
        buf.writeVarInt(msg.slot);
        buf.writeUtf(msg.perkId == null ? "" : msg.perkId, 96);
    }

    public static EquipActiveSkillPacket decode(FriendlyByteBuf buf) {
        return new EquipActiveSkillPacket(buf.readVarInt(), buf.readUtf(96));
    }

    public static void handle(EquipActiveSkillPacket msg, Supplier<NetworkEvent.Context> ctxSupplier) {
        NetworkEvent.Context ctx = ctxSupplier.get();
        ctx.enqueueWork(() -> {
            ServerPlayer sp = ctx.getSender();
            if (sp != null) {
                SkillCombatHandler.handleEquipActive(sp, msg.slot, msg.perkId);
            }
        });
        ctx.setPacketHandled(true);
    }
}
