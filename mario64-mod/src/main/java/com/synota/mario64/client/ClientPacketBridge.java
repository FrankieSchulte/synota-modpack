package com.synota.mario64.client;

import com.synota.mario64.block.PaintingPortalBlockEntity;
import com.synota.mario64.network.PaintingSplashPacket;
import com.synota.mario64.network.Sm64TransitionPacket;
import com.synota.mario64.network.StarCollectedPacket;
import com.synota.mario64.network.SyncSm64HudPacket;
import net.minecraft.client.Minecraft;
import net.minecraft.world.level.block.entity.BlockEntity;

/**
 * Isolated client-only packet handlers invoked safely via DistExecutor.
 */
public final class ClientPacketBridge {
    private ClientPacketBridge() {}

    public static void handleSyncHud(SyncSm64HudPacket msg) {
        ClientSm64State.syncHud(msg.stars(), msg.coins(), msg.redCoins(), msg.zoneName(), msg.inCourseOne());
    }

    public static void handleTransition(Sm64TransitionPacket msg) {
        ClientSm64State.triggerTransition(msg.type(), msg.subtitle());
    }

    public static void handleStarCollected(StarCollectedPacket msg) {
        ClientSm64State.triggerStarBanner(msg.starTitle(), msg.isNewStar(), msg.allStars());
    }

    public static void handlePaintingSplash(PaintingSplashPacket msg) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            return;
        }
        BlockEntity be = mc.level.getBlockEntity(msg.pos());
        if (be instanceof PaintingPortalBlockEntity portal) {
            portal.addRipple(msg.u(), msg.v(), msg.strength());
            // Add a secondary concentric wave right behind the primary impact for authentic liquid bounce!
            portal.addRipple(msg.u(), msg.v(), msg.strength() * 0.6f);
        }
    }
}
