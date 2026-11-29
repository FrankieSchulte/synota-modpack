package com.synota.mario64.network;

import com.synota.mario64.Mario64Mod;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

import java.util.Optional;

public final class Sm64Network {
    private static final String PROTOCOL_VERSION = "1";
    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            ResourceLocation.fromNamespaceAndPath(Mario64Mod.MOD_ID, "main"),
            () -> PROTOCOL_VERSION,
            PROTOCOL_VERSION::equals,
            PROTOCOL_VERSION::equals
    );

    private static int nextId = 0;

    private Sm64Network() {}

    public static void register() {
        CHANNEL.registerMessage(
                nextId++,
                Sm64MovePacket.class,
                Sm64MovePacket::encode,
                Sm64MovePacket::decode,
                Sm64MovePacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_SERVER)
        );
        CHANNEL.registerMessage(
                nextId++,
                SyncSm64HudPacket.class,
                SyncSm64HudPacket::encode,
                SyncSm64HudPacket::decode,
                SyncSm64HudPacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_CLIENT)
        );
        CHANNEL.registerMessage(
                nextId++,
                Sm64TransitionPacket.class,
                Sm64TransitionPacket::encode,
                Sm64TransitionPacket::decode,
                Sm64TransitionPacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_CLIENT)
        );
        CHANNEL.registerMessage(
                nextId++,
                StarCollectedPacket.class,
                StarCollectedPacket::encode,
                StarCollectedPacket::decode,
                StarCollectedPacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_CLIENT)
        );
        CHANNEL.registerMessage(
                nextId++,
                PaintingSplashPacket.class,
                PaintingSplashPacket::encode,
                PaintingSplashPacket::decode,
                PaintingSplashPacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_CLIENT)
        );
        CHANNEL.registerMessage(
                nextId++,
                Sm64HealthPacket.class,
                Sm64HealthPacket::encode,
                Sm64HealthPacket::decode,
                Sm64HealthPacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_CLIENT)
        );
        CHANNEL.registerMessage(
                nextId++,
                Sm64ActSelectPacket.class,
                Sm64ActSelectPacket::encode,
                Sm64ActSelectPacket::decode,
                Sm64ActSelectPacket::handle
        );
        CHANNEL.registerMessage(
                nextId++,
                Sm64DoorPacket.class,
                Sm64DoorPacket::encode,
                Sm64DoorPacket::decode,
                Sm64DoorPacket::handle
        );
        CHANNEL.registerMessage(
                nextId++,
                Sm64AnimSyncPacket.class,
                Sm64AnimSyncPacket::encode,
                Sm64AnimSyncPacket::decode,
                Sm64AnimSyncPacket::handle
        );
        CHANNEL.registerMessage(
                nextId++,
                Sm64ParticlePacket.class,
                Sm64ParticlePacket::encode,
                Sm64ParticlePacket::decode,
                Sm64ParticlePacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_CLIENT)
        );
    }

    public static void sendToServer(Object packet) {
        CHANNEL.sendToServer(packet);
    }

    public static void sendToPlayer(ServerPlayer player, Object packet) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), packet);
    }

    public static void sendAround(ServerLevel level, BlockPos pos, double radius, Object packet) {
        CHANNEL.send(
                PacketDistributor.NEAR.with(() -> new PacketDistributor.TargetPoint(
                        pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, radius, level.dimension())),
                packet
        );
    }
}
