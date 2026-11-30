package com.synota.core.network;

import com.synota.core.client.skills.ClientSkillState;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public record SyncSkillStatePacket(CompoundTag skillTag, boolean newlyLeveled) {
    public static void encode(SyncSkillStatePacket msg, FriendlyByteBuf buf) {
        buf.writeNbt(msg.skillTag);
        buf.writeBoolean(msg.newlyLeveled);
    }

    public static SyncSkillStatePacket decode(FriendlyByteBuf buf) {
        CompoundTag tag = buf.readNbt();
        boolean newly = buf.readBoolean();
        return new SyncSkillStatePacket(tag == null ? new CompoundTag() : tag, newly);
    }

    public static void handle(SyncSkillStatePacket msg, Supplier<NetworkEvent.Context> ctxSupplier) {
        NetworkEvent.Context ctx = ctxSupplier.get();
        ctx.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () ->
                ClientSkillState.applySync(msg.skillTag, msg.newlyLeveled)
        ));
        ctx.setPacketHandled(true);
    }
}
