package com.synota.core.network;

import com.synota.core.SynotaCore;
import com.synota.core.skills.SkillCombatHandler;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record PickSkillOfferPacket(int draftIndex, int choiceIndex) implements CustomPacketPayload {
    public static final Type<PickSkillOfferPacket> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(SynotaCore.MOD_ID, "pick_skill_offer"));

    public static final StreamCodec<FriendlyByteBuf, PickSkillOfferPacket> STREAM_CODEC =
            StreamCodec.of(PickSkillOfferPacket::encode, PickSkillOfferPacket::decode);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    private static void encode(FriendlyByteBuf buf, PickSkillOfferPacket pkt) {
        buf.writeVarInt(pkt.draftIndex);
        buf.writeVarInt(pkt.choiceIndex);
    }

    private static PickSkillOfferPacket decode(FriendlyByteBuf buf) {
        return new PickSkillOfferPacket(buf.readVarInt(), buf.readVarInt());
    }

    public static void handle(PickSkillOfferPacket pkt, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player) {
                SkillCombatHandler.handlePickOffer(player, pkt.draftIndex, pkt.choiceIndex);
            }
        });
    }
}
