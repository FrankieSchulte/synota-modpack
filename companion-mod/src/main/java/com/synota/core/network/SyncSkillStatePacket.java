package com.synota.core.network;

import com.synota.core.SynotaCore;
import com.synota.core.client.skills.ClientSkillState;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record SyncSkillStatePacket(CompoundTag data, boolean newlyLeveled) implements CustomPacketPayload {
    public static final Type<SyncSkillStatePacket> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(SynotaCore.MOD_ID, "sync_skill_state"));

    public static final StreamCodec<FriendlyByteBuf, SyncSkillStatePacket> STREAM_CODEC =
            StreamCodec.of(SyncSkillStatePacket::encode, SyncSkillStatePacket::decode);

    public SyncSkillStatePacket {
        data = data == null ? new CompoundTag() : data;
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    private static void encode(FriendlyByteBuf buf, SyncSkillStatePacket pkt) {
        buf.writeNbt(pkt.data);
        buf.writeBoolean(pkt.newlyLeveled);
    }

    private static SyncSkillStatePacket decode(FriendlyByteBuf buf) {
        CompoundTag tag = buf.readNbt();
        return new SyncSkillStatePacket(tag == null ? new CompoundTag() : tag, buf.readBoolean());
    }

    public static void handle(SyncSkillStatePacket pkt, IPayloadContext context) {
        context.enqueueWork(() -> ClientSkillState.applySync(pkt.data, pkt.newlyLeveled));
    }
}
