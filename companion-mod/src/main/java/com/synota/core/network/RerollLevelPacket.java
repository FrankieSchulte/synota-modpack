package com.synota.core.network;

import com.synota.core.SynotaCore;
import com.synota.core.skills.SkillCategory;
import com.synota.core.skills.SkillCombatHandler;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record RerollLevelPacket(int categoryOrdinal, int targetLevel) implements CustomPacketPayload {
    public static final Type<RerollLevelPacket> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(SynotaCore.MOD_ID, "reroll_level"));

    public static final StreamCodec<FriendlyByteBuf, RerollLevelPacket> STREAM_CODEC =
            StreamCodec.of(RerollLevelPacket::encode, RerollLevelPacket::decode);

    public RerollLevelPacket(SkillCategory category, int targetLevel) {
        this(category == null ? 0 : category.ordinal(), targetLevel);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    private static void encode(FriendlyByteBuf buf, RerollLevelPacket pkt) {
        buf.writeVarInt(pkt.categoryOrdinal);
        buf.writeVarInt(pkt.targetLevel);
    }

    private static RerollLevelPacket decode(FriendlyByteBuf buf) {
        return new RerollLevelPacket(buf.readVarInt(), buf.readVarInt());
    }

    public static void handle(RerollLevelPacket pkt, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player) {
                SkillCombatHandler.handleRerollLevel(
                        player,
                        SkillCategory.byOrdinal(pkt.categoryOrdinal),
                        pkt.targetLevel
                );
            }
        });
    }
}
