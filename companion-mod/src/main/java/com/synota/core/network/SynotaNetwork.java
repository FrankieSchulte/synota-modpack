package com.synota.core.network;

import com.synota.core.SynotaCore;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

import java.util.Optional;

public final class SynotaNetwork {
    private static final String PROTOCOL_VERSION = "4";
    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            ResourceLocation.fromNamespaceAndPath(SynotaCore.MOD_ID, "main"),
            () -> PROTOCOL_VERSION,
            PROTOCOL_VERSION::equals,
            PROTOCOL_VERSION::equals
    );

    private static int nextId = 0;

    private SynotaNetwork() {}

    public static void register() {
        CHANNEL.registerMessage(
                nextId++,
                SyncPlayerProgressPacket.class,
                SyncPlayerProgressPacket::encode,
                SyncPlayerProgressPacket::decode,
                SyncPlayerProgressPacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_CLIENT)
        );
        CHANNEL.registerMessage(
                nextId++,
                ShowBannerPacket.class,
                ShowBannerPacket::encode,
                ShowBannerPacket::decode,
                ShowBannerPacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_CLIENT)
        );
        CHANNEL.registerMessage(
                nextId++,
                ShowToastPacket.class,
                ShowToastPacket::encode,
                ShowToastPacket::decode,
                ShowToastPacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_CLIENT)
        );
        CHANNEL.registerMessage(
                nextId++,
                SyncCoinBalancePacket.class,
                SyncCoinBalancePacket::encode,
                SyncCoinBalancePacket::decode,
                SyncCoinBalancePacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_CLIENT)
        );
        CHANNEL.registerMessage(
                nextId++,
                SyncWalletUiPacket.class,
                SyncWalletUiPacket::encode,
                SyncWalletUiPacket::decode,
                SyncWalletUiPacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_CLIENT)
        );
        CHANNEL.registerMessage(
                nextId++,
                WalletActionPacket.class,
                WalletActionPacket::encode,
                WalletActionPacket::decode,
                WalletActionPacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_SERVER)
        );
        CHANNEL.registerMessage(
                nextId++,
                SyncSkillStatePacket.class,
                SyncSkillStatePacket::encode,
                SyncSkillStatePacket::decode,
                SyncSkillStatePacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_CLIENT)
        );
        CHANNEL.registerMessage(
                nextId++,
                PickSkillOfferPacket.class,
                PickSkillOfferPacket::encode,
                PickSkillOfferPacket::decode,
                PickSkillOfferPacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_SERVER)
        );
        CHANNEL.registerMessage(
                nextId++,
                EquipActiveSkillPacket.class,
                EquipActiveSkillPacket::encode,
                EquipActiveSkillPacket::decode,
                EquipActiveSkillPacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_SERVER)
        );
        CHANNEL.registerMessage(
                nextId++,
                TriggerActiveSkillPacket.class,
                TriggerActiveSkillPacket::encode,
                TriggerActiveSkillPacket::decode,
                TriggerActiveSkillPacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_SERVER)
        );
    }

    public static void sendToPlayer(ServerPlayer player, Object packet) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), packet);
    }

    public static void sendToServer(Object packet) {
        CHANNEL.sendToServer(packet);
    }
}
