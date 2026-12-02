package com.synota.core.network;

import com.synota.core.SynotaCore;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

/**
 * NeoForge 1.21.1 CustomPacketPayload network registry for Synota Core.
 */
public final class SynotaNetwork {
    public static final String PROTOCOL_VERSION = "2";

    private SynotaNetwork() {}

    public static void registerPayloads(final RegisterPayloadHandlersEvent event) {
        final PayloadRegistrar registrar = event.registrar(PROTOCOL_VERSION);

        // S2C (Server -> Client)
        registrar.playToClient(
                SyncPlayerProgressPacket.TYPE,
                SyncPlayerProgressPacket.STREAM_CODEC,
                SyncPlayerProgressPacket::handle
        );
        registrar.playToClient(
                ShowBannerPacket.TYPE,
                ShowBannerPacket.STREAM_CODEC,
                ShowBannerPacket::handle
        );
        registrar.playToClient(
                ShowToastPacket.TYPE,
                ShowToastPacket.STREAM_CODEC,
                ShowToastPacket::handle
        );
        registrar.playToClient(
                SyncCoinBalancePacket.TYPE,
                SyncCoinBalancePacket.STREAM_CODEC,
                SyncCoinBalancePacket::handle
        );
        registrar.playToClient(
                SyncWalletUiPacket.TYPE,
                SyncWalletUiPacket.STREAM_CODEC,
                SyncWalletUiPacket::handle
        );
        registrar.playToClient(
                SyncSkillStatePacket.TYPE,
                SyncSkillStatePacket.STREAM_CODEC,
                SyncSkillStatePacket::handle
        );

        // C2S (Client -> Server)
        registrar.playToServer(
                WalletActionPacket.TYPE,
                WalletActionPacket.STREAM_CODEC,
                WalletActionPacket::handle
        );
        registrar.playToServer(
                PickSkillOfferPacket.TYPE,
                PickSkillOfferPacket.STREAM_CODEC,
                PickSkillOfferPacket::handle
        );
        registrar.playToServer(
                RerollLevelPacket.TYPE,
                RerollLevelPacket.STREAM_CODEC,
                RerollLevelPacket::handle
        );

        SynotaCore.LOGGER.debug("Registered {} NeoForge payload handlers (protocol v{}).", SynotaCore.MOD_ID, PROTOCOL_VERSION);
    }

    public static void sendToPlayer(ServerPlayer player, CustomPacketPayload packet) {
        if (player == null || packet == null) return;
        PacketDistributor.sendToPlayer(player, packet);
    }

    public static void sendToServer(CustomPacketPayload packet) {
        if (packet == null) return;
        PacketDistributor.sendToServer(packet);
    }
}
