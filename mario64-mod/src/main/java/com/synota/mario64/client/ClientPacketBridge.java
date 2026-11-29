package com.synota.mario64.client;

import com.synota.mario64.block.PaintingPortalBlockEntity;
import com.synota.mario64.client.sm64.Sm64CutsceneController;
import com.synota.mario64.client.sm64.Sm64MarioRendererFix;
import com.synota.mario64.client.sm64.Sm64ParticleManager;
import com.synota.mario64.compat.Retro64Bridge;
import com.synota.mario64.dimension.Sm64Dimension;
import com.synota.mario64.network.PaintingSplashPacket;
import com.synota.mario64.network.Sm64ActSelectPacket;
import com.synota.mario64.network.Sm64AnimSyncPacket;
import com.synota.mario64.network.Sm64DoorPacket;
import com.synota.mario64.network.Sm64HealthPacket;
import com.synota.mario64.network.Sm64ParticlePacket;
import com.synota.mario64.network.Sm64TransitionPacket;
import com.synota.mario64.network.StarCollectedPacket;
import com.synota.mario64.network.SyncSm64HudPacket;
import net.minecraft.client.Minecraft;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;

/**
 * Isolated client-only packet handlers invoked safely via DistExecutor.
 * Hooks cleanly into Retro64Bridge, Sm64StarSelectScreen, and Sm64CutsceneController!
 */
public final class ClientPacketBridge {
    private ClientPacketBridge() {}

    public static void handleSyncHud(SyncSm64HudPacket msg) {
        ClientSm64State.syncHud(
                msg.stars(), msg.coins(), msg.redCoins(), msg.bestCourseCoins(),
                msg.stageId(), msg.zoneName(), msg.inCourse(),
                msg.wingCapUnlocked(), msg.cannonsUnlocked()
        );
    }

    public static void handleRemoteAnimSync(Sm64AnimSyncPacket msg) {
        Sm64MarioRendererFix.setRemoteAnimOverride(msg.playerEntityId(), msg.animId(), msg.animFrame(), msg.animYaw());
    }

    public static void handleParticle(Sm64ParticlePacket msg) {
        Sm64ParticleManager.spawnBurst(
                msg.type(), msg.x(), msg.y(), msg.z(),
                msg.count(), msg.spread(), msg.scale(), msg.tintRgb()
        );
    }

    public static void handleTransition(Sm64TransitionPacket msg) {
        if (msg.type() == Sm64TransitionPacket.CANNON_LAUNCH) {
            if (msg.hasDest()) {
                Retro64Bridge.fireFromCannon(new Vec3(msg.destX(), msg.destY(), msg.destZ()));
            }
            Retro64Bridge.playRomSound("SOUND_GENERAL2_BOBOMB_EXPLOSION");
            return;
        }

        ClientSm64State.triggerTransition(msg.type(), msg.subtitle());
        Sm64CutsceneController.cancelDoorCutsceneOnWarp();
        if (msg.hasDest()) {
            Vec3 dest = new Vec3(msg.destX(), msg.destY(), msg.destZ());
            Retro64Bridge.teleportMario(dest);
            if (Sm64Dimension.detectZone(dest.x, dest.z) == Sm64Dimension.Zone.COURTYARD
                    && msg.type() == Sm64TransitionPacket.PIPE_CIRCLE) {
                Sm64CutsceneController.triggerOpeningIntroIfFirstTime();
            }
        }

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
        Sm64CutsceneController.startStarGetSequence(msg.exitsCourse());
    }

    public static void handlePaintingSplash(PaintingSplashPacket msg) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            return;
        }
        BlockEntity be = mc.level.getBlockEntity(msg.pos());
        if (be instanceof PaintingPortalBlockEntity portal) {
            portal.addRipple(msg.u(), msg.v(), msg.strength());
            portal.addRipple(msg.u(), msg.v(), msg.strength() * 0.6f);
        }
        if (msg.strength() >= 0.8f) {
            Retro64Bridge.playRomSound("SOUND_MENU_ENTER_HOLE");
        }
    }

    public static void handleHealth(Sm64HealthPacket msg) {
        Retro64Bridge.applySm64HealthDelta(msg.wedgesDelta(), new Vec3(msg.srcX(), msg.srcY(), msg.srcZ()));
        Minecraft mc = Minecraft.getInstance();
        boolean underwater = mc.player != null && mc.player.isInWater();
        switch (msg.coinSoundType()) {
            case Sm64HealthPacket.SOUND_COIN_YELLOW, Sm64HealthPacket.SOUND_COIN_BLUE ->
                    Retro64Bridge.playRomSound(underwater ? "SOUND_GENERAL_COIN_WATER" : "SOUND_GENERAL_COIN");
            case Sm64HealthPacket.SOUND_COIN_RED ->
                    Retro64Bridge.playRomSound("SOUND_MENU_COLLECT_RED_COIN");
            default -> {}
        }
    }

    public static void handleActSelect(Sm64ActSelectPacket msg) {
        Minecraft mc = Minecraft.getInstance();
        if (msg.action() == Sm64ActSelectPacket.S2C_OPEN_STAR_SELECT) {
            // Play the authentic 1996 SM64 24-tick painting dive-in splash & white fade BEFORE opening Star Select!
            Sm64CutsceneController.startPaintingEnterCutscene(msg.courseId());
        } else if (msg.action() == Sm64ActSelectPacket.S2C_PLAY_INTRO_CUTSCENE) {
            Sm64CutsceneController.startOpeningIntro(false);
        } else if (msg.action() == Sm64ActSelectPacket.S2C_PLAY_PAINTING_EXIT) {
            Sm64CutsceneController.startPaintingExitCutscene(msg.actIndex() != 0);
        } else if (msg.action() == Sm64ActSelectPacket.S2C_PLAY_CHAIN_CHOMP_CUTSCENE) {
            Sm64CutsceneController.startChainChompFreedCutscene();
        } else if (msg.action() == Sm64ActSelectPacket.S2C_ACTIVATE_WING_CAP) {
            Retro64Bridge.activateWingCap("totwc".equals(msg.courseId()));
        } else if (msg.action() == Sm64ActSelectPacket.S2C_PLAY_TELEPORT_SFX) {
            Retro64Bridge.playRomSound("SOUND_ACTION_TELEPORT");
        }
    }

    public static void handleDoorPacket(Sm64DoorPacket msg) {
        if (msg.action() == Sm64DoorPacket.S2C_DOOR_LOCKED) {
            int need = Math.max(1, msg.starsRequired() - msg.starsHave());
            String plural = (msg.starsRequired() == 1) ? "Star" : "Stars";
            String morePlural = (need == 1) ? "Star" : "Stars";
            Retro64Bridge.playRomSound("SOUND_MENU_CAMERA_BUZZ");
            Sm64CutsceneController.openDialog(java.util.List.of(
                    "It takes the power of " + msg.starsRequired() + " " + plural,
                    "to open this door.",
                    "You need " + need + " more " + morePlural + "."
            ));
        } else if (msg.action() == Sm64DoorPacket.S2C_DOOR_OPEN_CUTSCENE) {
            Sm64CutsceneController.startDoorCutscene(
                    msg.starSlidingDoor(),
                    msg.unlockingStarDoor(),
                    new Vec3(msg.doorX(), msg.doorY(), msg.doorZ()),
                    msg.walkYawDeg(),
                    new Vec3(msg.exitX(), msg.exitY(), msg.exitZ())
            );
        } else if (msg.action() == Sm64DoorPacket.S2C_DOOR_EXIT_CUTSCENE) {
            Sm64CutsceneController.startDoorArrivalCloseCutscene(
                    msg.starSlidingDoor(),
                    new Vec3(msg.doorX(), msg.doorY(), msg.doorZ()),
                    msg.walkYawDeg(),
                    new Vec3(msg.exitX(), msg.exitY(), msg.exitZ())
            );
        }
    }
}
