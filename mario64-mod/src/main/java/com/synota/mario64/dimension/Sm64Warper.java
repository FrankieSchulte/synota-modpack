package com.synota.mario64.dimension;

import com.synota.mario64.entity.Sm64DoorEntity;
import com.synota.mario64.network.PaintingSplashPacket;
import com.synota.mario64.network.Sm64ActSelectPacket;
import com.synota.mario64.network.Sm64Network;
import com.synota.mario64.network.Sm64TransitionPacket;
import com.synota.mario64.network.SyncSm64HudPacket;
import com.synota.mario64.registry.ModSounds;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Handles all seamless warping between the Overworld and the Mushroom Kingdom zones,
 * preserving exact player Overworld return coordinates in persistent NBT!
 */
public final class Sm64Warper {
    public static final String RETURN_TAG_KEY = "mario64_return";
    private static final Map<UUID, Long> WARP_COOLDOWNS = new HashMap<>();

    private Sm64Warper() {}

    public static boolean canWarpNow(ServerPlayer player) {
        long now = System.currentTimeMillis();
        long last = WARP_COOLDOWNS.getOrDefault(player.getUUID(), 0L);
        return (now - last) >= 1500L;
    }

    public static void markWarpCooldown(ServerPlayer player) {
        WARP_COOLDOWNS.put(player.getUUID(), System.currentTimeMillis());
    }

    public static void markExtendedWarpCooldown(ServerPlayer player, long extraMs) {
        WARP_COOLDOWNS.put(player.getUUID(), System.currentTimeMillis() + Math.max(0L, extraMs));
    }

    /** Gently steps Mario clear of a course painting when the player cancels Star Select with Esc! */
    public static void stepAwayFromPainting(ServerPlayer player, String courseId) {
        markExtendedWarpCooldown(player, 2200L);
        Vec3 safePos = Sm64Dimension.LOBBY_NEAR_PAINTING;
        float safeYaw = -90.0f; // Facing +X away from the Bob-omb painting into the room!
        if (player.level() instanceof ServerLevel sl) {
            player.teleportTo(sl, safePos.x, safePos.y, safePos.z, safeYaw, 0.0f);
            Sm64Network.sendToPlayer(player, new Sm64TransitionPacket(
                    Sm64TransitionPacket.PAINTING_SPLASH, "", true, safePos.x, safePos.y, safePos.z
            ));
        }
    }

    private static void markWarped(ServerPlayer player) {
        markWarpCooldown(player);
    }

    public static void saveReturnLocationIfOutside(ServerPlayer player) {
        if (Sm64Dimension.isMushroomKingdom(player.level())) {
            return;
        }
        CompoundTag ret = new CompoundTag();
        ret.putString("dim", player.level().dimension().location().toString());
        ret.putDouble("x", player.getX());
        ret.putDouble("y", player.getY() + 0.25);
        ret.putDouble("z", player.getZ());
        ret.putFloat("yaw", player.getYRot());
        ret.putFloat("pitch", player.getXRot());
        player.getPersistentData().put(RETURN_TAG_KEY, ret);
    }

    public static boolean warpToZone(ServerPlayer player, Sm64Dimension.Zone zone, byte transitionType) {
        Sm64StageRegistry.StageDef stage = Sm64StageRegistry.byMeshId(zone.meshId);
        return warpToStage(player, stage, transitionType);
    }

    public static boolean warpToStage(ServerPlayer player, Sm64StageRegistry.StageDef stage, byte transitionType) {
        boolean ok = warpToCoords(player, stage.spawnPos(), stage.spawnYaw(), 0.0f, transitionType, stage.displayName(), stage);
        if (ok && "totwc".equals(stage.id())) {
            // Tower of the Wing Cap spawns Mario mid-air soaring with Wing Cap!
            Sm64Network.sendToPlayer(player, new Sm64ActSelectPacket(Sm64ActSelectPacket.S2C_ACTIVATE_WING_CAP, 0, "totwc"));
        }
        return ok;
    }

    /** Enters a main course for a specific Act (1..6): resets live run coins to 0, applies Act spawns & warps! */
    public static boolean enterCourseAct(ServerPlayer player, String courseId, int actIndex) {
        MinecraftServer server = player.getServer();
        if (server == null) {
            return false;
        }
        ServerLevel mkLevel = server.getLevel(Sm64Dimension.MUSHROOM_KINGDOM);
        if (mkLevel == null) {
            return false;
        }
        Sm64StageRegistry.StageDef stage = Sm64StageRegistry.byId(courseId);
        Sm64SavedData data = Sm64SavedData.get(mkLevel);
        data.resetRunCoins(player.getUUID());
        int prevAct = data.getActiveCourseAct(stage.id());
        data.setActiveCourseAct(stage.id(), actIndex);
        Sm64StructurePlacer.ensureStagePlaced(mkLevel, stage);
        // If nobody is currently inside this course (or Act changed while course is empty), refresh course entities for the selected Act!
        boolean othersInStage = false;
        for (ServerPlayer other : mkLevel.players()) {
            if (other.getId() != player.getId() && Sm64StageRegistry.detectStage(other.position()).id().equals(stage.id())) {
                othersInStage = true;
                break;
            }
        }
        if (!othersInStage || prevAct != actIndex) {
            Sm64StructurePlacer.resetStage(mkLevel, stage);
        }
        return warpToStage(player, stage, Sm64TransitionPacket.PAINTING_SPLASH);
    }

    /** Exits any main or secret course cleanly back to its exact Grand Lobby return spot (resets live run coins!). */
    public static boolean exitCurrentCourse(ServerPlayer player, boolean victoryStar) {
        if (!(player.level() instanceof ServerLevel sl)) {
            return false;
        }
        Sm64StageRegistry.StageDef cur = Sm64StageRegistry.detectStage(player.position());
        Sm64SavedData.get(sl).resetRunCoins(player.getUUID());
        if (cur.isMainCourse()) {
            return warpToLobbyPaintingExit(player, victoryStar);
        }
        // Secret courses (e.g., Tower of the Wing Cap) return cleanly onto Peach's Castle Lobby Sun Carpet!
        return warpToCoords(
                player, cur.exitReturnPos(), cur.exitReturnYaw(), 0.0f,
                Sm64TransitionPacket.PIPE_CIRCLE, Sm64StageRegistry.LOBBY.displayName(), Sm64StageRegistry.LOBBY
        );
    }

    public static boolean warpToCourtyardFrontSteps(ServerPlayer player) {
        return warpToCoords(
                player,
                Sm64Dimension.COURTYARD_FRONT_STEPS,
                Sm64Dimension.COURTYARD_FRONT_STEPS_YAW,
                0.0f,
                Sm64TransitionPacket.DOOR_FADE,
                Sm64Dimension.Zone.COURTYARD.displayName
        );
    }

    /**
     * Authentic 1:1 1996 SM64 Courtyard -> Grand Lobby door transition!
     * Spawns Mario RIGHT inside the Grand Lobby south double doorway (-1023, 0, 2110) with both
     * double doors wide open behind him, walking forward smoothly as they swing shut!
     */
    public static boolean warpToLobbyViaDoor(ServerPlayer player) {
        // Place server player cleanly inside the Grand Lobby (2.9 blocks clear of exit door!) while
        // client Door Closing cutscene glides Mario smoothly from the doorway to stepOut as doors shut!
        Vec3 stepOut = Sm64Dimension.fromSm64(Sm64Dimension.ORIGIN_LOBBY, -1023, 15, 1790);
        boolean ok = warpToCoords(
                player, stepOut, 180.0f, 0.0f,
                Sm64TransitionPacket.DOOR_FADE, Sm64Dimension.Zone.LOBBY.displayName
        );
        if (ok && player.level() instanceof ServerLevel sl) {
            markExtendedWarpCooldown(player, 2000L);
            triggerNearestDoorArrivalClose(sl, player, Sm64Dimension.LOBBY_EXIT_DOOR, stepOut, 180.0f);
        }
        return ok;
    }

    /**
     * Authentic 1:1 1996 SM64 Grand Lobby -> Castle Courtyard door transition!
     * Spawns Mario cleanly down the castle front red-carpet steps while the client arrival cutscene
     * walks him smoothly out of the open double doors as both doors swing shut behind him!
     */
    public static boolean warpToCourtyardViaDoor(ServerPlayer player) {
        Vec3 stepOut = Sm64Dimension.fromSm64(Sm64Dimension.ORIGIN_COURTYARD, 0, 818, -2760);
        boolean ok = warpToCoords(
                player, stepOut, 0.0f, 0.0f,
                Sm64TransitionPacket.DOOR_FADE, Sm64Dimension.Zone.COURTYARD.displayName
        );
        if (ok && player.level() instanceof ServerLevel sl) {
            markExtendedWarpCooldown(player, 2000L);
            triggerNearestDoorArrivalClose(sl, player, Sm64Dimension.COURTYARD_FRONT_DOOR, stepOut, 0.0f);
        }
        return ok;
    }

    private static void triggerNearestDoorArrivalClose(ServerLevel sl, ServerPlayer player, Vec3 doorHint, Vec3 stepOut, float walkYawDeg) {
        net.minecraft.world.phys.AABB search = new net.minecraft.world.phys.AABB(
                doorHint.x - 4.0, doorHint.y - 3.0, doorHint.z - 4.0,
                doorHint.x + 4.0, doorHint.y + 4.0, doorHint.z + 4.0
        );
        java.util.List<Sm64DoorEntity> doors = sl.getEntitiesOfClass(Sm64DoorEntity.class, search);
        if (!doors.isEmpty()) {
            doors.get(0).triggerArrivalDoorClose(sl, player, stepOut, walkYawDeg);
        }
    }

    public static boolean warpToLobbyNearPainting(ServerPlayer player, byte transitionType) {
        return warpToCoords(
                player,
                Sm64Dimension.LOBBY_NEAR_PAINTING,
                Sm64Dimension.LOBBY_NEAR_PAINTING_YAW,
                0.0f,
                transitionType,
                Sm64Dimension.Zone.LOBBY.displayName
        );
    }

    /**
     * Authentic 1996 SM64 Painting Exit! Spawns Mario right in the Bob-omb Battlefield painting canvas,
     * ripples the liquid painting for all nearby players, and triggers the client Painting Exit Cutscene
     * (ACT_EXIT_AIRBORNE -> landing -> ACT_EXIT_LAND_SAVE_DIALOG hat adjust -> ACT_IDLE)!
     */
    public static boolean warpToLobbyPaintingExit(ServerPlayer player, boolean victoryStar) {
        boolean ok = warpToCoords(
                player,
                Sm64Dimension.LOBBY_PAINTING_EXIT_POS,
                -90.0f, // Facing +X out of the painting into the room!
                0.0f,
                Sm64TransitionPacket.PAINTING_SPLASH,
                Sm64Dimension.Zone.LOBBY.displayName
        );
        if (ok) {
            BlockPos paintingPos = BlockPos.containing(Sm64Dimension.LOBBY_BOB_PAINTING_CENTER);
            if (player.level() instanceof ServerLevel sl) {
                for (ServerPlayer sp : sl.players()) {
                    if (sp.distanceToSqr(Sm64Dimension.LOBBY_BOB_PAINTING_CENTER) < 48.0 * 48.0) {
                        Sm64Network.sendToPlayer(sp, new PaintingSplashPacket(paintingPos, 0.5f, 0.5f, 1.0f));
                    }
                }
            }
            Sm64Network.sendToPlayer(player, new Sm64ActSelectPacket(Sm64ActSelectPacket.S2C_PLAY_PAINTING_EXIT, victoryStar ? 1 : 0));
        }
        return ok;
    }

    private static boolean warpToCoords(
            ServerPlayer player,
            Vec3 dest,
            float yaw,
            float pitch,
            byte transitionType,
            String subtitle
    ) {
        return warpToCoords(player, dest, yaw, pitch, transitionType, subtitle, Sm64StageRegistry.detectStage(dest));
    }

    private static boolean warpToCoords(
            ServerPlayer player,
            Vec3 dest,
            float yaw,
            float pitch,
            byte transitionType,
            String subtitle,
            Sm64StageRegistry.StageDef targetStage
    ) {
        MinecraftServer server = player.getServer();
        if (server == null) {
            return false;
        }
        ServerLevel mkLevel = server.getLevel(Sm64Dimension.MUSHROOM_KINGDOM);
        if (mkLevel == null) {
            player.sendSystemMessage(Component.literal("Mushroom Kingdom dimension is not loaded!").withStyle(ChatFormatting.RED));
            return false;
        }

        saveReturnLocationIfOutside(player);
        Sm64StructurePlacer.ensureStagePlaced(mkLevel, targetStage);
        markWarped(player);

        // Send screen wipe + exact destination coords so Retro64 preloads collision & teleports cleanly!
        Sm64Network.sendToPlayer(player, new Sm64TransitionPacket(transitionType, subtitle, true, dest.x, dest.y, dest.z));

        player.stopRiding();
        player.setDeltaMovement(Vec3.ZERO);
        player.resetFallDistance();
        player.teleportTo(mkLevel, dest.x, dest.y, dest.z, yaw, pitch);
        player.setDeltaMovement(Vec3.ZERO);
        player.hurtMarked = true;

        SoundEvent sound = switch (transitionType) {
            case Sm64TransitionPacket.PAINTING_SPLASH -> ModSounds.PAINTING_SPLASH.get();
            case Sm64TransitionPacket.DOOR_FADE -> ModSounds.STAR_DOOR_CHIME.get();
            default -> ModSounds.PIPE_WARP.get();
        };
        mkLevel.playSound(null, player.blockPosition(), sound, SoundSource.PLAYERS, 0.95f, 1.0f);
        syncHudToPlayer(player, mkLevel);
        return true;
    }

    public static boolean warpBackToOverworld(ServerPlayer player) {
        MinecraftServer server = player.getServer();
        if (server == null) {
            return false;
        }
        markWarped(player);
        Sm64Network.sendToPlayer(player, new Sm64TransitionPacket(Sm64TransitionPacket.PIPE_CIRCLE, "Returning Home..."));

        ServerLevel targetLevel = server.overworld();
        BlockPos fallback = targetLevel.getSharedSpawnPos();
        double x = fallback.getX() + 0.5;
        double y = fallback.getY() + 1.0;
        double z = fallback.getZ() + 0.5;
        float yaw = 0.0f;
        float pitch = 0.0f;

        CompoundTag persistent = player.getPersistentData();
        if (persistent.contains(RETURN_TAG_KEY)) {
            CompoundTag ret = persistent.getCompound(RETURN_TAG_KEY);
            ResourceLocation dimId = ResourceLocation.tryParse(ret.getString("dim"));
            if (dimId != null) {
                ResourceKey<Level> key = ResourceKey.create(Registries.DIMENSION, dimId);
                ServerLevel saved = server.getLevel(key);
                if (saved != null && !Sm64Dimension.isMushroomKingdom(saved)) {
                    targetLevel = saved;
                    x = ret.getDouble("x");
                    y = ret.getDouble("y");
                    z = ret.getDouble("z");
                    yaw = ret.getFloat("yaw");
                    pitch = ret.getFloat("pitch");
                }
            }
        }

        player.stopRiding();
        player.setDeltaMovement(Vec3.ZERO);
        player.resetFallDistance();
        player.teleportTo(targetLevel, x, y, z, yaw, pitch);
        player.hurtMarked = true;
        targetLevel.playSound(null, player.blockPosition(), ModSounds.PIPE_WARP.get(), SoundSource.PLAYERS, 0.95f, 1.08f);
        return true;
    }

    public static void syncHudToPlayer(ServerPlayer player, ServerLevel mkLevel) {
        Sm64SavedData data = Sm64SavedData.get(mkLevel);
        Set<String> stars = data.getPlayerStars(player.getUUID());
        int coins = data.getCoins(player.getUUID());
        Sm64StageRegistry.StageDef stage = Sm64StageRegistry.detectStage(player.position());
        String courseKey = stage.isCourse() ? stage.id() : "bob";
        int red = data.getCourseRedCoinCount(courseKey);
        int bestCoins = data.getCourseBestCoins(courseKey);
        Sm64Network.sendToPlayer(player, new SyncSm64HudPacket(
                stars,
                coins,
                red,
                bestCoins,
                stage.id(),
                stage.displayName(),
                stage.isCourse(),
                data.isWingCapUnlocked(),
                data.areCourseCannonsUnlocked(courseKey)
        ));
    }

    public static void syncHudToAll(ServerLevel mkLevel) {
        for (ServerPlayer sp : mkLevel.players()) {
            syncHudToPlayer(sp, mkLevel);
        }
    }
}
