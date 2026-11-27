package com.synota.mario64.compat;

import com.synota.mario64.Mario64Mod;
import com.synota.mario64.client.ClientSm64State;
import com.synota.mario64.client.sm64.Sm64BinaryMesh;
import com.synota.mario64.dimension.Sm64Dimension;
import com.synota.mario64.entity.KingBobOmbEntity;
import com.synota.mario64.entity.LaunchCannonEntity;
import com.synota.mario64.network.Sm64MovePacket;
import com.synota.mario64.network.Sm64Network;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;
import org.joml.Vector3f;

import java.lang.reflect.Array;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.List;

/**
 * Pure-reflection client integration bridge for Retro64 (1.2.4 Forge 1.20.1) + libsm64!
 * Zero hard compile dependency: if Retro64 is installed, Mario is automatically enabled ONLY
 * inside mario64_dimension:mushroom_kingdom, strictly disabled & toggle-blocked outside, fed
 * exact 1:1 1996 N64 sloped collision triangles + castle moat water levels, and backed by
 * authentic N64 ROM music & SFX. If Retro64 is not installed, falls back cleanly to pure Java!
 */
@Mod.EventBusSubscriber(modid = Mario64Mod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class Retro64Bridge {
    // SM64 C action constants (from sm64-master/include/sm64.h)
    private static final int ACT_GROUND_POUND = 0x008008A9;
    private static final int ACT_GROUND_POUND_LAND = 0x0080023C;
    private static final int ACT_PUNCHING = 0x00800380;
    private static final int ACT_MOVE_PUNCHING = 0x00800457;
    private static final int ACT_JUMP_KICK = 0x018008AC;
    private static final int ACT_DIVE = 0x0188088A;
    private static final int ACT_DIVE_SLIDE = 0x00880456;

    // SM64 surface type sanitization (keep authentic slope physics, strip death/camera/warp flags)
    private static final short SURFACE_DEFAULT = 0x0000;
    private static final short SURFACE_HANGABLE = 0x0005;
    private static final short SURFACE_DEATH_PLANE = 0x000A;
    private static final short SURFACE_VERY_SLIPPERY = 0x0013;
    private static final short SURFACE_SLIPPERY = 0x0014;
    private static final short SURFACE_NOT_SLIPPERY = 0x0015;
    private static final short SURFACE_NOISE_SLIPPERY = 0x0029;
    private static final short SURFACE_NOISE_VERY_SLIPPERY = 0x002A;

    private static boolean initAttempted = false;
    private static boolean available = false;

    // Cached reflection handles into com.dylanpdx.retro64.*
    private static Field envInitializedField;
    private static Field envSelfMCharField;
    private static Method getIsMCharMethod;
    private static Method mCharOnMethod;
    private static Method mCharOffMethod;
    private static Method getMToggleMethod;
    private static Method getMMenuMethod;

    private static Class<?> sm64SurfaceClass;
    private static Method surfaceToArrayMethod;
    private static Method surfaceWriteMethod;
    private static Method surfaceGetPointerMethod;
    private static Field surfaceTypeField;
    private static Field surfaceForceField;
    private static Field surfaceTerrainField;
    private static Field surfaceVerticesField;

    private static Constructor<?> surfaceObjectCtor;
    private static Constructor<?> objectTransformCtor;
    private static Method movingSurfacesLoadMethod;
    private static Method surfaceObjectDeleteMethod;
    private static Method mCharSetWaterLevelMethod;
    private static Method playMusicMethod;
    private static Method playSoundGlobalMethod;

    private static Field mCharIdField;
    private static Field mCharStateField;
    private static Method mCharTeleportVec3Method;
    private static Method mCharSetVelocityMethod;
    private static Field stateActionField;
    private static Field statePositionField;

    private static Object libsm64Instance;
    private static Method stopBgMusicMethod;
    private static Method getCurrentBgMusicMethod;

    private static Class<?> seqIdEnumClass;
    private static Method seqIdGetValueMethod;
    private static Class<?> sm64SoundsEnumClass;

    // Active N64 collision object state (strong refs prevent JNA native memory GC!)
    private static Sm64Dimension.Zone loadedZone = null;
    private static int loadedSurfaceObjectId = -1;
    private static Object activeSurfaceArrayRef = null;
    private static Object activeSurfaceObjectRef = null;

    // Active ROM music & action edge-trigger tracking
    private static int currentMusicSeqId = -1;
    private static int musicHoldTicks = 0;
    private static int outdoorAmbientCooldown = 0;
    private static int prevMarioAction = 0;
    private static int groundPoundPacketCooldown = 0;
    private static int autoEnableCooldown = 0;

    private Retro64Bridge() {}

    public static boolean isRetro64Loaded() {
        ensureInit();
        return available;
    }

    /** True while Retro64 is actively driving Mario physics for the local player. */
    public static boolean isRetro64MarioActive() {
        ensureInit();
        if (!available) {
            return false;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || !Sm64Dimension.isMushroomKingdom(mc.level)) {
            return false;
        }
        try {
            return isLibInitialized()
                    && Boolean.TRUE.equals(getIsMCharMethod.invoke(null, mc.player))
                    && envSelfMCharField.get(null) != null;
        } catch (Throwable ignored) {
            return false;
        }
    }

    private static void ensureInit() {
        if (initAttempted) {
            return;
        }
        initAttempted = true;
        if (!ModList.get().isLoaded("retro64")) {
            return;
        }
        try {
            Class<?> envCls = Class.forName("com.dylanpdx.retro64.SM64EnvManager");
            envInitializedField = envCls.getField("initialized");
            envSelfMCharField = envCls.getField("selfMChar");

            Class<?> remoteCls = Class.forName("com.dylanpdx.retro64.RemoteMCharHandler");
            getIsMCharMethod = remoteCls.getMethod("getIsMChar", Player.class);
            mCharOnMethod = remoteCls.getMethod("mCharOn", Player.class);
            mCharOffMethod = remoteCls.getMethod("mCharOff", Player.class);

            Class<?> keybindsCls = Class.forName("com.dylanpdx.retro64.Keybinds");
            getMToggleMethod = keybindsCls.getMethod("getMToggle");
            getMMenuMethod = keybindsCls.getMethod("getMMenu");

            sm64SurfaceClass = Class.forName("com.dylanpdx.retro64.sm64.libsm64.SM64Surface");
            surfaceToArrayMethod = sm64SurfaceClass.getMethod("toArray", int.class);
            surfaceWriteMethod = sm64SurfaceClass.getMethod("write");
            surfaceGetPointerMethod = sm64SurfaceClass.getMethod("getPointer");
            surfaceTypeField = sm64SurfaceClass.getField("type");
            surfaceForceField = sm64SurfaceClass.getField("force");
            surfaceTerrainField = sm64SurfaceClass.getField("terrain");
            surfaceVerticesField = sm64SurfaceClass.getField("vertices");

            Class<?> surfObjCls = Class.forName("com.dylanpdx.retro64.sm64.libsm64.SM64SurfaceObject");
            Class<?> xformCls = Class.forName("com.dylanpdx.retro64.sm64.libsm64.SM64ObjectTransform");
            Class<?> pointerCls = Class.forName("com.sun.jna.Pointer");
            objectTransformCtor = xformCls.getConstructor(float[].class, float[].class);
            surfaceObjectCtor = surfObjCls.getConstructor(xformCls, int.class, pointerCls);

            Class<?> libSm64Cls = Class.forName("com.dylanpdx.retro64.sm64.libsm64.LibSM64");
            movingSurfacesLoadMethod = libSm64Cls.getMethod("MovingSurfacesLoad", surfObjCls);
            surfaceObjectDeleteMethod = libSm64Cls.getMethod("SurfaceObjectDelete", int.class);
            mCharSetWaterLevelMethod = libSm64Cls.getMethod("MCharSetWaterLevel", int.class, int.class);
            playMusicMethod = libSm64Cls.getMethod("playMusic", int.class);

            sm64SoundsEnumClass = Class.forName("com.dylanpdx.retro64.sm64.libsm64.SM64Sounds");
            playSoundGlobalMethod = libSm64Cls.getMethod("playSoundGlobal", sm64SoundsEnumClass);

            seqIdEnumClass = Class.forName("com.dylanpdx.retro64.sm64.libsm64.SeqId");
            seqIdGetValueMethod = seqIdEnumClass.getMethod("getValue");

            Class<?> mCharCls = Class.forName("com.dylanpdx.retro64.sm64.libsm64.MChar");
            mCharIdField = mCharCls.getField("id");
            mCharStateField = mCharCls.getField("state");
            mCharTeleportVec3Method = mCharCls.getMethod("teleport", Vec3.class);
            mCharSetVelocityMethod = mCharCls.getMethod("setVelocity", Vector3f.class);

            Class<?> stateCls = Class.forName("com.dylanpdx.retro64.sm64.libsm64.SM64MCharState");
            stateActionField = stateCls.getField("action");
            statePositionField = stateCls.getField("position");

            Class<?> libIfaceCls = Class.forName("com.dylanpdx.retro64.sm64.libsm64.Libsm64Library");
            libsm64Instance = libIfaceCls.getField("INSTANCE").get(null);
            stopBgMusicMethod = libIfaceCls.getMethod("sm64_stop_background_music", short.class);
            getCurrentBgMusicMethod = libIfaceCls.getMethod("sm64_get_current_background_music");

            available = true;
            Mario64Mod.LOGGER.info("[mario64_dimension] Retro64 1.2.4 detected — Hybrid A 1:1 SM64 collision, physics, & ROM audio bridge ACTIVE!");
        } catch (Throwable t) {
            Mario64Mod.LOGGER.error("[mario64_dimension] Retro64 detected, but bridge binding failed: {}", t.getMessage());
        }
    }

    private static boolean isLibInitialized() {
        try {
            return envInitializedField != null && envInitializedField.getBoolean(null);
        } catch (Throwable ignored) {
            return false;
        }
    }

    /**
     * Runs BEFORE Retro64's clientEvents.gameTick so we strictly lock Mario mode to
     * mario64_dimension:mushroom_kingdom and suppress Epic Fight inside the dimension!
     */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onClientTickPre(TickEvent.ClientTickEvent event) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || mc.level == null) {
            return;
        }

        boolean inMk = Sm64Dimension.isMushroomKingdom(mc.level);
        if (inMk) {
            EpicFightBridge.enforceVanillaModeInMushroomKingdom();
        }

        ensureInit();
        if (!available) {
            return;
        }

        try {
            if (!inMk) {
                // STRICT DIMENSION LOCK: outside Mushroom Kingdom, block Retro64 toggles & force Mario OFF!
                suppressKey((KeyMapping) getMToggleMethod.invoke(null));
                suppressKey((KeyMapping) getMMenuMethod.invoke(null));
                if (Boolean.TRUE.equals(getIsMCharMethod.invoke(null, player))) {
                    mCharOffMethod.invoke(null, player);
                }
                if (loadedSurfaceObjectId >= 0) {
                    unloadActiveCollisionMesh();
                }
                if (currentMusicSeqId >= 0) {
                    stopBackgroundMusic();
                }
            } else {
                // Inside Mushroom Kingdom: suppress manual Mario toggle key so players stay Mario
                // (unless flying in Creative or riding a Launch Cannon, where Retro64 naturally pauses).
                suppressKey((KeyMapping) getMToggleMethod.invoke(null));

                // Ensure the active zone's 1:1 N64 collision mesh is ALREADY loaded before Retro64 ticks Mario!
                if (isLibInitialized()) {
                    Sm64Dimension.Zone zone = Sm64Dimension.detectZone(player.getZ());
                    ensureZoneCollisionLoaded(zone);
                }
            }
        } catch (Throwable ignored) {
        }
    }

    /**
     * Runs AFTER Retro64's clientEvents.gameTick to auto-enable Mario inside Mushroom Kingdom,
     * apply exact moat water levels, sync Mario Ground Pound / punch attacks to the server,
     * and drive authentic 1996 N64 ROM background music!
     */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onClientTickPost(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || mc.level == null || mc.isPaused()) {
            return;
        }
        if (!Sm64Dimension.isMushroomKingdom(mc.level)) {
            return;
        }

        ensureInit();
        if (!available || !isLibInitialized()) {
            return;
        }

        try {
            Sm64Dimension.Zone zone = Sm64Dimension.detectZone(player.getZ());
            ensureZoneCollisionLoaded(zone);

            boolean canBeMario = !player.getAbilities().flying
                    && !player.isSpectator()
                    && !(player.getVehicle() instanceof LaunchCannonEntity);
            boolean isMario = Boolean.TRUE.equals(getIsMCharMethod.invoke(null, player));

            if (canBeMario && !isMario) {
                if (autoEnableCooldown > 0) {
                    autoEnableCooldown--;
                } else {
                    mCharOnMethod.invoke(null, player);
                    autoEnableCooldown = 10;
                    // Immediately snap Mario cleanly to player position once enabled
                    Object selfMChar = envSelfMCharField.get(null);
                    if (selfMChar != null) {
                        mCharTeleportVec3Method.invoke(selfMChar, player.position());
                    }
                }
            } else if (!canBeMario && isMario) {
                mCharOffMethod.invoke(null, player);
            }

            Object selfMChar = envSelfMCharField.get(null);
            if (isMario && selfMChar != null) {
                updateWaterLevel(zone, selfMChar);
                pollMarioActionInteractions(selfMChar);
            }

            updateZoneMusic(mc, player, zone);
        } catch (Throwable ignored) {
        }
    }

    @SubscribeEvent
    public static void onClientDisconnect(ClientPlayerNetworkEvent.LoggingOut event) {
        unloadActiveCollisionMesh();
        stopBackgroundMusic();
        prevMarioAction = 0;
        autoEnableCooldown = 0;
    }

    /**
     * Loads the exact 1:1 N64 sloped collision triangles for the given zone into libsm64 via
     * LibSM64.MovingSurfacesLoad(SM64SurfaceObject), replacing any previous zone's mesh cleanly.
     */
    public static void ensureZoneCollisionLoaded(Sm64Dimension.Zone zone) {
        if (zone == loadedZone && loadedSurfaceObjectId >= 0) {
            return;
        }
        ensureInit();
        if (!available || !isLibInitialized()) {
            return;
        }

        unloadActiveCollisionMesh();

        Sm64BinaryMesh mesh = Sm64BinaryMesh.getLevelMesh(zone.meshId);
        if (mesh == null || mesh.colTris.length == 0) {
            return;
        }

        try {
            // Filter out SURFACE_DEATH_PLANE so Mario falls cleanly to Lakitu Void Rescue
            int validCount = 0;
            for (Sm64BinaryMesh.ColTri ct : mesh.colTris) {
                if (ct.type() != SURFACE_DEATH_PLANE) {
                    validCount++;
                }
            }
            if (validCount == 0) {
                return;
            }

            Object proto = sm64SurfaceClass.getDeclaredConstructor().newInstance();
            Object arr = surfaceToArrayMethod.invoke(proto, validCount);

            int idx = 0;
            for (Sm64BinaryMesh.ColTri ct : mesh.colTris) {
                if (ct.type() == SURFACE_DEATH_PLANE) {
                    continue;
                }
                Object surf = Array.get(arr, idx++);
                surfaceTypeField.setShort(surf, sanitizeSurfaceType(ct.type()));
                surfaceForceField.setShort(surf, (short) 0);
                surfaceTerrainField.setShort(surf, ct.terrain());
                surfaceVerticesField.set(surf, ct.verts());
                surfaceWriteMethod.invoke(surf);
            }

            Object firstSurf = Array.get(arr, 0);
            surfaceWriteMethod.invoke(firstSurf);
            Object ptr = surfaceGetPointerMethod.invoke(firstSurf);

            float[] pos = new float[]{
                    (float) (zone.origin.x * Sm64Dimension.SM64_SCALE),
                    (float) (zone.origin.y * Sm64Dimension.SM64_SCALE),
                    (float) (zone.origin.z * Sm64Dimension.SM64_SCALE)
            };
            float[] rot = new float[]{0.0f, 0.0f, 0.0f};
            Object xform = objectTransformCtor.newInstance(pos, rot);
            Object surfObj = surfaceObjectCtor.newInstance(xform, validCount, ptr);

            int handle = (Integer) movingSurfacesLoadMethod.invoke(null, surfObj);
            loadedSurfaceObjectId = handle;
            loadedZone = zone;
            activeSurfaceArrayRef = arr;
            activeSurfaceObjectRef = surfObj;

            Mario64Mod.LOGGER.info("[mario64_dimension] Loaded {} exact 1:1 N64 collision triangles for {} (handle={})",
                    validCount, zone.displayName, handle);
        } catch (Throwable t) {
            Mario64Mod.LOGGER.error("[mario64_dimension] Failed to inject N64 collision into libsm64 for {}: {}",
                    zone.meshId, t.getMessage());
        }
    }

    private static void unloadActiveCollisionMesh() {
        if (loadedSurfaceObjectId >= 0 && available && isLibInitialized()) {
            try {
                surfaceObjectDeleteMethod.invoke(null, loadedSurfaceObjectId);
            } catch (Throwable ignored) {
            }
        }
        loadedSurfaceObjectId = -1;
        loadedZone = null;
        activeSurfaceArrayRef = null;
        activeSurfaceObjectRef = null;
    }

    private static short sanitizeSurfaceType(short raw) {
        return switch (raw) {
            case SURFACE_VERY_SLIPPERY, SURFACE_NOISE_VERY_SLIPPERY -> SURFACE_VERY_SLIPPERY;
            case SURFACE_SLIPPERY, SURFACE_NOISE_SLIPPERY -> SURFACE_SLIPPERY;
            case SURFACE_NOT_SLIPPERY -> SURFACE_NOT_SLIPPERY;
            case SURFACE_HANGABLE -> SURFACE_HANGABLE;
            default -> SURFACE_DEFAULT;
        };
    }

    /** Updates libsm64's exact water level for Peach's Castle Moat water boxes! */
    private static void updateWaterLevel(Sm64Dimension.Zone zone, Object selfMChar) {
        try {
            Sm64BinaryMesh mesh = Sm64BinaryMesh.getLevelMesh(zone.meshId);
            int id = mCharIdField.getInt(selfMChar);
            if (mesh == null || mesh.waterBoxes.length == 0) {
                mCharSetWaterLevelMethod.invoke(null, id, -100000);
                return;
            }
            Object state = mCharStateField.get(selfMChar);
            if (state == null) {
                return;
            }
            float[] pos = (float[]) statePositionField.get(state);
            float relX = pos[0] - (float) (zone.origin.x * Sm64Dimension.SM64_SCALE);
            float relZ = pos[2] - (float) (zone.origin.z * Sm64Dimension.SM64_SCALE);
            int waterLevel = -100000;
            for (Sm64BinaryMesh.WaterBox wb : mesh.waterBoxes) {
                int minX = Math.min(wb.x1(), wb.x2());
                int maxX = Math.max(wb.x1(), wb.x2());
                int minZ = Math.min(wb.z1(), wb.z2());
                int maxZ = Math.max(wb.z1(), wb.z2());
                if (relX >= minX && relX <= maxX && relZ >= minZ && relZ <= maxZ) {
                    int worldYSm64 = (int) Math.round(zone.origin.y * Sm64Dimension.SM64_SCALE + wb.y());
                    if (worldYSm64 > waterLevel) {
                        waterLevel = worldYSm64;
                    }
                }
            }
            mCharSetWaterLevelMethod.invoke(null, id, waterLevel);
        } catch (Throwable ignored) {
        }
    }

    /**
     * Bridges Retro64 Mario's real N64 Ground Pound landing & melee attacks straight to our server
     * gameplay logic (driving Chain Chomp's stake, smashing '!' blocks, stomping Goombas, stunning King Bob-omb!).
     */
    private static void pollMarioActionInteractions(Object selfMChar) {
        try {
            if (groundPoundPacketCooldown > 0) {
                groundPoundPacketCooldown--;
            }
            Object state = mCharStateField.get(selfMChar);
            if (state == null) {
                return;
            }
            int action = stateActionField.getInt(state);
            boolean landedGroundPound = (action == ACT_GROUND_POUND_LAND && prevMarioAction != ACT_GROUND_POUND_LAND)
                    || (prevMarioAction == ACT_GROUND_POUND && action != ACT_GROUND_POUND && action != ACT_GROUND_POUND_LAND);

            if (landedGroundPound && groundPoundPacketCooldown == 0) {
                Sm64Network.sendToServer(new Sm64MovePacket(Sm64MovePacket.ACTION_GROUND_POUND_LAND, 0, -1, 0));
                ClientSm64State.triggerMoveBadge("GROUND POUND!", 0xFF6B35);
                groundPoundPacketCooldown = 8;
            } else if ((action == ACT_PUNCHING || action == ACT_MOVE_PUNCHING || action == ACT_JUMP_KICK
                    || action == ACT_DIVE || action == ACT_DIVE_SLIDE) && prevMarioAction != action) {
                // Also let classic SM64 Punch / Kick / Dive trigger nearby '!' Exclamation Blocks cleanly!
                if (groundPoundPacketCooldown == 0) {
                    Sm64Network.sendToServer(new Sm64MovePacket(Sm64MovePacket.ACTION_PUNCH_HIT, 0, 0, 0));
                    groundPoundPacketCooldown = 6;
                }
            }
            prevMarioAction = action;
        } catch (Throwable ignored) {
        }
    }

    /** Plays authentic 1996 SM64 ROM background music per zone (Castle Lobby, Bob-omb Battlefield, King Bob-omb Boss!). */
    private static void updateZoneMusic(Minecraft mc, LocalPlayer player, Sm64Dimension.Zone zone) {
        if (musicHoldTicks > 0) {
            musicHoldTicks--;
            return;
        }

        String desiredSeq = null;
        if (zone == Sm64Dimension.Zone.LOBBY) {
            desiredSeq = "SEQ_LEVEL_INSIDE_CASTLE";
        } else if (zone == Sm64Dimension.Zone.BOBOMB) {
            boolean nearBoss = false;
            AABB bossCheck = player.getBoundingBox().inflate(26.0, 14.0, 26.0);
            List<KingBobOmbEntity> bosses = mc.level.getEntitiesOfClass(KingBobOmbEntity.class, bossCheck,
                    b -> b.isAlive() && !b.isRemoved());
            if (!bosses.isEmpty()) {
                nearBoss = true;
            }
            desiredSeq = nearBoss ? "SEQ_EVENT_BOSS" : "SEQ_LEVEL_GRASS";
        } else {
            // Peach's Castle Courtyard: authentic 1996 silent courtyard with gentle chirping birds!
            if (currentMusicSeqId >= 0) {
                stopBackgroundMusic();
            }
            if (outdoorAmbientCooldown > 0) {
                outdoorAmbientCooldown--;
            } else {
                playRomSound("SOUND_AIR_CASTLE_OUTDOORS_AMBIENT");
                outdoorAmbientCooldown = 140;
            }
            return;
        }

        int seqVal = resolveSeqId(desiredSeq);
        if (seqVal >= 0 && seqVal != currentMusicSeqId) {
            try {
                if (currentMusicSeqId >= 0) {
                    stopBackgroundMusic();
                }
                playMusicMethod.invoke(null, seqVal);
                currentMusicSeqId = seqVal;
            } catch (Throwable ignored) {
            }
        }
    }

    /** Teleports Retro64's native Mario seamlessly and preloads destination zone's collision mesh first! */
    public static void teleportMario(Vec3 dest) {
        ensureInit();
        if (!available || !isLibInitialized()) {
            return;
        }
        try {
            Sm64Dimension.Zone destZone = Sm64Dimension.detectZone(dest.z);
            ensureZoneCollisionLoaded(destZone);
            Object selfMChar = envSelfMCharField.get(null);
            if (selfMChar != null) {
                mCharTeleportVec3Method.invoke(selfMChar, dest);
                mCharSetVelocityMethod.invoke(selfMChar, new Vector3f(0.0f, 0.0f, 0.0f));
            }
        } catch (Throwable ignored) {
        }
    }

    /** Applies a velocity launch to Retro64 Mario (e.g. when blasting out of a Launch Cannon!). */
    public static void launchMarioVelocity(Vec3 vel) {
        ensureInit();
        if (!available || !isLibInitialized()) {
            return;
        }
        try {
            Object selfMChar = envSelfMCharField.get(null);
            if (selfMChar != null) {
                mCharSetVelocityMethod.invoke(selfMChar, new Vector3f((float) vel.x, (float) vel.y, (float) vel.z));
            }
        } catch (Throwable ignored) {
        }
    }

    /** Plays any real 1996 SM64 ROM sound effect by its Retro64 SM64Sounds enum name! */
    public static boolean playRomSound(String enumName) {
        ensureInit();
        if (!available || !isLibInitialized()) {
            return false;
        }
        try {
            @SuppressWarnings({"unchecked", "rawtypes"})
            Object snd = Enum.valueOf((Class<? extends Enum>) sm64SoundsEnumClass, enumName);
            playSoundGlobalMethod.invoke(null, snd);
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }

    /** Plays a short SM64 musical fanfare (like Star Collect / Star Spawn / Puzzle Solved) from the ROM! */
    public static boolean playRomFanfare(String seqEnumName, int holdTicks) {
        ensureInit();
        if (!available || !isLibInitialized()) {
            return false;
        }
        int seqVal = resolveSeqId(seqEnumName);
        if (seqVal < 0) {
            return false;
        }
        try {
            stopBackgroundMusic();
            playMusicMethod.invoke(null, seqVal);
            currentMusicSeqId = seqVal;
            musicHoldTicks = holdTicks;
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }

    private static void stopBackgroundMusic() {
        if (!available || !isLibInitialized()) {
            currentMusicSeqId = -1;
            return;
        }
        try {
            short cur = (Short) getCurrentBgMusicMethod.invoke(libsm64Instance);
            if (cur >= 0) {
                stopBgMusicMethod.invoke(libsm64Instance, cur);
            }
            if (currentMusicSeqId >= 0) {
                stopBgMusicMethod.invoke(libsm64Instance, (short) currentMusicSeqId);
            }
        } catch (Throwable ignored) {
        }
        currentMusicSeqId = -1;
    }

    private static int resolveSeqId(String enumName) {
        if (seqIdEnumClass == null) {
            return -1;
        }
        try {
            @SuppressWarnings({"unchecked", "rawtypes"})
            Object seq = Enum.valueOf((Class<? extends Enum>) seqIdEnumClass, enumName);
            return (Integer) seqIdGetValueMethod.invoke(seq);
        } catch (Throwable ignored) {
            return -1;
        }
    }

    private static void suppressKey(KeyMapping key) {
        if (key == null) {
            return;
        }
        key.setDown(false);
        while (key.consumeClick()) {
            // Drain queued clicks
        }
    }
}
