package com.synota.mario64.client;

import com.synota.mario64.block.PaintingPortalBlockEntity;
import com.synota.mario64.compat.Retro64Bridge;
import com.synota.mario64.network.PaintingSplashPacket;
import com.synota.mario64.network.Sm64TransitionPacket;
import com.synota.mario64.network.StarCollectedPacket;
import com.synota.mario64.network.SyncSm64HudPacket;
import net.minecraft.client.Minecraft;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;

/**
 * Isolated client-only packet handlers invoked safely via DistExecutor.
 * Hooks seamlessly into Retro64Bridge for authentic 1996 ROM SFX, fanfares, and zero-rubberband warps!
 */
public final class ClientPacketBridge {
    private ClientPacketBridge() {}

    public static void handleSyncHud(SyncSm64HudPacket msg) {
        ClientSm64State.syncHud(msg.stars(), msg.coins(), msg.redCoins(), msg.zoneName(), msg.inCourseOne());
    }

    public static void handleTransition(Sm64TransitionPacket msg) {
        if (msg.type() == Sm64TransitionPacket.CANNON_LAUNCH) {
            if (msg.hasDest()) {
                Retro64Bridge.launchMarioVelocity(new Vec3(msg.destX(), msg.destY(), msg.destZ()));
            }
            Retro64Bridge.playRomSound("SOUND_GENERAL2_BOBOMB_EXPLOSION");
            return;
        }

        ClientSm64State.triggerTransition(msg.type(), msg.subtitle());
        if (msg.hasDest()) {
            Retro64Bridge.teleportMario(new Vec3(msg.destX(), msg.destY(), msg.destZ()));
        }

        // Authentic 1996 N64 ROM warp sound when Retro64 is installed!
        switch (msg.type()) {
            case Sm64TransitionPacket.PAINTING_SPLASH -> {
                Retro64Bridge.playRomSound("SOUND_MENU_ENTER_HOLE");
                Retro64Bridge.playRomSound("SOUND_MENU_STAR_SOUND_LETS_A_GO");
            }
            case Sm64TransitionPacket.DOOR_FADE -> Retro64Bridge.playRomSound("SOUND_GENERAL_OPEN_WOOD_DOOR");
            default -> Retro64Bridge.playRomSound("SOUND_MENU_ENTER_PIPE");
        }
    }

    public static void handleStarCollected(StarCollectedPacket msg) {
        ClientSm64State.triggerStarBanner(msg.starTitle(), msg.isNewStar(), msg.allStars());
        Retro64Bridge.playRomFanfare("SEQ_EVENT_CUTSCENE_COLLECT_STAR", 92);
        Retro64Bridge.playRomSound("SOUND_MCHAR_HERE_WE_GO");
    }

    public static void handlePaintingSplash(PaintingSplashPacket msg) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            return;
        }
        BlockEntity be = mc.level.getBlockEntity(msg.pos());
        if (be instanceof PaintingPortalBlockEntity portal) {
            portal.addRipple(msg.u(), msg.v(), msg.strength());
            // Secondary concentric wave right behind primary impact for authentic SM64 liquid bounce!
            portal.addRipple(msg.u(), msg.v(), msg.strength() * 0.6f);
        }
        if (msg.strength() >= 0.8f) {
            Retro64Bridge.playRomSound("SOUND_MENU_ENTER_HOLE");
        }
    }
}
