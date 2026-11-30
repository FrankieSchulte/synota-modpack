package com.synota.mario64.compat;

import com.synota.mario64.Mario64Mod;
import com.synota.mario64.client.ClientSm64State;
import com.synota.mario64.client.sm64.Sm64BinaryMesh;
import com.synota.mario64.client.sm64.Sm64CutsceneController;
import com.synota.mario64.client.sm64.Sm64DynamicCollision;
import com.synota.mario64.client.sm64.Sm64LevelObjects;
import com.synota.mario64.client.sm64.Sm64MarioRendererFix;
import com.synota.mario64.client.sm64.Sm64ParticleManager;
import com.synota.mario64.client.sm64.Sm64PauseScreen;
import com.synota.mario64.dimension.Sm64Dimension;
import com.synota.mario64.dimension.Sm64StageRegistry;
import com.synota.mario64.entity.BobOmbBuddyEntity;
import com.synota.mario64.entity.BobOmbEntity;
import com.synota.mario64.entity.KingBobOmbEntity;
import com.synota.mario64.entity.LaunchCannonEntity;
import com.synota.mario64.entity.Sm64DoorEntity;
import com.synota.mario64.entity.ToadEntity;
import com.synota.mario64.network.Sm64ActSelectPacket;
import com.synota.mario64.network.Sm64AnimSyncPacket;
import com.synota.mario64.network.Sm64DoorPacket;
import com.synota.mario64.network.Sm64MovePacket;
import com.synota.mario64.network.Sm64Network;
import com.synota.mario64.network.Sm64ParticlePacket;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.client.event.MovementInputUpdateEvent;
import net.minecraftforge.client.event.sound.PlaySoundEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;
import org.joml.Vector3f;
import org.lwjgl.glfw.GLFW;

import java.lang.reflect.Array;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

/**
 * Pure-reflection client integration bridge for Retro64 (1.2.4 Forge 1.20.1) + libsm64!
 * Handles:
 *  - Strict dimension-locking of Mario mode to mario64_dimension:mushroom_kingdom
 *  - Exact 1:1 N64 sloped collision injection via LibSM64.MovingSurfacesLoad
 *  - Exact 1996 SM64 health system (2176 = 0x0880 max, <256 fatal, +/-64 HP/frame)
 *  - Interactive Bubbly Tree climbing + Tree-Top Balance & Backflip off Top
 *  - Interactive 1996 Wooden Signpost reading & Opening Intro controls
 *  - Authentic 1996 N64 ROM BGM, SFX, Star Dance animations & mod compat bridges!
 */
@Mod.EventBusSubscriber(modid = Mario64Mod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class Retro64Bridge {
    // SM64 C action constants (from sm64-master/include/sm64.h)
    public static final int ACT_IDLE = 0x0C400201;
    public static final int ACT_GROUND_POUND = 0x008008A9;
    public static final int ACT_GROUND_POUND_LAND = 0x0080023C;
    public static final int ACT_PUNCHING = 0x00800380;
    public static final int ACT_MOVE_PUNCHING = 0x00800457;
    public static final int ACT_JUMP_KICK = 0x018008AC;
    public static final int ACT_DIVE = 0x0188088A;
    public static final int ACT_DIVE_SLIDE = 0x00880456;
    public static final int ACT_BACKFLIP = 0x01000883;
    public static final int ACT_STAR_DANCE_EXIT = 0x00001302;
    public static final int ACT_STAR_DANCE_NO_EXIT = 0x00001307;
    public static final int ACT_PULLING_DOOR = 0x00001320;
    public static final int ACT_PUSHING_DOOR = 0x00001321;
    public static final int ACT_EMERGE_FROM_PIPE = 0x00001923;
    public static final int ACT_EXIT_AIRBORNE = 0x00001926;
    public static final int ACT_EXIT_LAND_SAVE_DIALOG = 0x00001327;
    public static final int ACT_UNLOCKING_STAR_DOOR = 0x0000132F;
    public static final int ACT_ENTERING_STAR_DOOR = 0x00001331;
    public static final int ACT_SHOT_FROM_CANNON = 0x00880898;
    public static final int ACT_FLYING = 0x10880899;
    public static final int ACT_GROUP_MASK = 0x000001C0;
    public static final int ACT_GROUP_SUBMERGED = 0x000000C0;

    // Exact 1996 SM64 Cap State Flags (from sm64-master/include/sm64.h)
    public static final int MCHAR_NORMAL_CAP = 0x00000001;
    public static final int MCHAR_WING_CAP = 0x00000008;
    public static final int MCHAR_CAP_ON_HEAD = 0x00000010;
    private static final int WING_CAP_DURATION_TICKS = 800; // 40 seconds (1996 SM64 Wing Cap timer!)
    private static final int WING_CAP_WARN_TICKS = 100;     // 5 seconds flashing warning

    // Exact 1996 SM64 Mario Skeletal Animation IDs (from sm64-master/include/mario_animation_ids.h)
    public static final short ANIM_CLIMB_UP_POLE = 0x05;         // loopEnd 0x5A (90)
    public static final short ANIM_HANDSTAND_IDLE = 0x09;        // loopEnd 0x34 (52)
    public static final short ANIM_HANDSTAND_JUMP = 0x0A;        // loopEnd 0x24 (36)
    public static final short ANIM_IDLE_ON_POLE = 0x0D;          // loopEnd 0x70 (112)
    public static final short ANIM_WALK_WITH_LIGHT_OBJ = 0x16;   // loopEnd 0x64 (100)
    public static final short ANIM_IDLE_WITH_LIGHT_OBJ = 0x3F;   // loopEnd 0x3D (61)
    public static final short ANIM_THROW_LIGHT_OBJECT = 0x52;    // loopEnd 0x0B (11)
    public static final short ANIM_IDLE_HEAVY_OBJ = 0x7D;        // loopEnd 0x28 (40)
    public static final short ANIM_HEAVY_THROW = 0xB9;           // loopEnd 0x19 (25)
    public static final short ANIM_WALK_WITH_HEAVY_OBJ = 0xBB;   // loopEnd 0x61 (97)

    public record DynamicSurfaceHandle(int handle, Object surfArrRef, Object surfObjRef) {}

    // SM64 surface type sanitization (preserves authentic lava, quicksand, ice/slippery, hangable, wind!)
    private static final short SURFACE_DEFAULT = 0x0000;
    private static final short SURFACE_BURNING = 0x0001;
    private static final short SURFACE_HANGABLE = 0x0005;
    private static final short SURFACE_SLOW = 0x0009;
    private static final short SURFACE_DEATH_PLANE = 0x000A;
    private static final short SURFACE_VERY_SLIPPERY = 0x0013;
    private static final short SURFACE_SLIPPERY = 0x0014;
    private static final short SURFACE_NOT_SLIPPERY = 0x0015;
    private static final short SURFACE_SHALLOW_QUICKSAND = 0x0021;
    private static final short SURFACE_DEEP_QUICKSAND = 0x0022;
    private static final short SURFACE_INSTANT_QUICKSAND = 0x0023;
    private static final short SURFACE_DEEP_MOVING_QUICKSAND = 0x0024;
    private static final short SURFACE_SHALLOW_MOVING_QUICKSAND = 0x0025;
    private static final short SURFACE_QUICKSAND = 0x0026;
    private static final short SURFACE_MOVING_QUICKSAND = 0x0027;
    // Exact 1996 surface_terrains.h values: 0x0029 = SURFACE_NOISE_DEFAULT, 0x002A = SURFACE_NOISE_SLIPPERY!
    private static final short SURFACE_NOISE_DEFAULT = 0x0029;
    private static final short SURFACE_NOISE_SLIPPERY = 0x002A;
    private static final short SURFACE_HARD_SLIPPERY = 0x0035;
    private static final short SURFACE_HARD_VERY_SLIPPERY = 0x0036;
    private static final short SURFACE_HARD_NOT_SLIPPERY = 0x0037;
    private static final short SURFACE_VERTICAL_WIND = 0x0038;

    private static boolean initAttempted = false;
    private static boolean available = false;

    // Cached reflection handles into com.dylanpdx.retro64.*
    private static Field envInitializedField;
    private static Field envSelfMCharField;
    private static Field envLastVolField;
    private static Method getIsMCharMethod;
    private static Method mCharOnMethod;
    private static Method mCharOffMethod;
    private static Method getMToggleMethod;
    private static Method getMMenuMethod;
    private static Method getActKeyMethod;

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
    private static Field libSurfaceObjectsField;
    private static Field surfObjTransformField;
    private static Method mCharChangeActionIntMethod;
    private static Method mCharChangeStateMethod;
    private static Method playMusicMethod;
    private static Method playSoundGlobalMethod;

    private static Field mCharIdField;
    private static Field mCharStateField;
    private static Method mCharTeleportVec3Method;
    private static Method mCharSetVelocityMethod;
    private static Method mCharDamageMethod;
    private static Method mCharHealMethod;
    private static Field stateActionField;
    private static Field stateHealthField;
    private static Field stateFaceAngleField;

    private static Object libsm64Instance;
    private static Method stopBgMusicMethod;
    private static Method getCurrentBgMusicMethod;
    private static Method sm64SetVolumeMethod;
    private static Method surfaceObjectMoveMethod;
    private static Method mCharSetAngleMethod;
    private static Method mCharSetWaterLevelMethod;
    private static Method mCharSetGasLevelMethod;

    private static boolean attackMirroredToAct = false;
    private static int cachedMarioAction = 0;

    private static Class<?> seqIdEnumClass;
    private static Method seqIdGetValueMethod;
    private static Class<?> sm64SoundsEnumClass;

    // Active N64 collision object state (strong refs prevent JNA native memory GC!)
    private static Sm64StageRegistry.StageDef loadedStage = null;
    private static int loadedSurfaceObjectId = -1;
    @SuppressWarnings("unused")
    private static Object activeSurfaceArrayRef = null;
    @SuppressWarnings("unused")
    private static Object activeSurfaceObjectRef = null;

    // Audio, Wing Cap timer & action tracking
    private static int currentMusicSeqId = -1;
    private static int musicHoldTicks = 0;
    private static float lastAppliedAudioVol = -1.0f;
    private static int wingCapTicksRemaining = 0;
    private static int outdoorAmbientCooldown = 0;
    private static int prevMarioAction = 0;
    private static int groundPoundPacketCooldown = 0;
    private static int autoEnableCooldown = 0;
    private static int deathRespawnCooldown = 0;

    // Interactive Bubbly Tree Climbing + Tree-Top Balance & Backflip state!
    private static Vec3 climbingTreeWorldPos = null;
    private static float climbHeight = 0.0f;
    private static float climbAngle = 0.0f;
    private static int climbSoundCooldown = 0;
    private static int treeRegrabCooldown = 0;
    private static final float TREE_TOP_HEIGHT = 4.35f;

    // Authentic 1996 Native MChar.animUpdate() Skeletal Animation Override (cross-platform macOS/Win/Linux!)
    // Powers pole/tree-hugging, tree-top handstand, carrying & throwing King Bob-omb / Bob-ombs!
    private static short overrideAnimId = -1;
    private static float overrideAnimFrame = 0.0f;
    private static short overrideAnimYaw = 0;
    private static short lastSentOverrideAnimId = -1;
    private static int animSyncTickCounter = 0;
    private static boolean wasCarryingHeavy = false;
    private static boolean wasCarryingLight = false;
    private static int throwBurstTicks = 0;
    private static short throwBurstAnimId = -1;
    private static int throwBurstLoopEnd = 12;

    // Nearby Wooden Signpost state!
    private static Sm64LevelObjects.Signpost nearestSignpost = null;

    private Retro64Bridge() {}

    public static boolean hasMarioAnimOverride() {
        return overrideAnimId >= 0;
    }

    public static short getOverrideAnimId() {
        return overrideAnimId;
    }

    public static short getOverrideAnimFrame() {
        return (short) Math.max(0, Math.floor(overrideAnimFrame));
    }

    public static short getOverrideAnimYawShort() {
        return overrideAnimYaw;
    }

    public static boolean isRetro64Loaded() {
        ensureInit();
        return available;
    }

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

    /** Returns Mario's exact raw 1996 SM64 health (0..2176 = 0x0880, <256 fatal). */
    public static int getMarioRawHealth() {
        ensureInit();
        if (!available || !isLibInitialized()) {
            Minecraft mc = Minecraft.getInstance();
            if (mc.player == null) return 0x0880;
            float frac = mc.player.getHealth() / Math.max(1.0f, mc.player.getMaxHealth());
            return Math.round(frac * 0x0880);
        }
        try {
            Object selfMChar = envSelfMCharField.get(null);
            if (selfMChar != null) {
                Object state = mCharStateField.get(selfMChar);
                if (state != null) {
                    return stateHealthField.getShort(state) & 0xFFFF;
                }
            }
        } catch (Throwable ignored) {
        }
        return 0x0880;
    }

    /** Returns Mario's 0..8 SM64 health wedges (2176 -> 8, <256 -> 0). */
    public static int getMarioHealthWedges() {
        int raw = getMarioRawHealth();
        if (raw < 0x0100) {
            return 0;
        }
        return Mth.clamp((raw & 0xFF00) >> 8, 0, 8);
    }

    public static boolean isNearSignpost() {
        return nearestSignpost != null;
    }

    public static boolean isClimbingTree() {
        return climbingTreeWorldPos != null;
    }

    public static boolean isAtTreeTop() {
        return climbingTreeWorldPos != null && climbHeight >= TREE_TOP_HEIGHT - 0.15f;
    }

    /** Exact world position for locking Mario smoothly onto the tree trunk at full render framerate! */
    public static Vec3 getTreeClimbTargetPos() {
        if (climbingTreeWorldPos == null) {
            return null;
        }
        float trunkRad = (climbHeight >= TREE_TOP_HEIGHT - 0.15f) ? 0.0f : 0.58f;
        return new Vec3(
                climbingTreeWorldPos.x + Mth.cos(climbAngle) * trunkRad,
                climbingTreeWorldPos.y + climbHeight,
                climbingTreeWorldPos.z + Mth.sin(climbAngle) * trunkRad
        );
    }

    public static float getTreeClimbFaceRad() {
        return (float) Math.atan2(-Mth.cos(climbAngle), -Mth.sin(climbAngle));
    }

    /** Called every render frame while climbing so libsm64 gravity/collision never pushes Mario off the trunk! */
    public static void lockTreeClimbFrame(Object mChar, Player player) {
        Vec3 target = getTreeClimbTargetPos();
        if (target == null || mChar == null) {
            return;
        }
        try {
            setMarioFaceAngle(getTreeClimbFaceRad());
            mCharTeleportVec3Method.invoke(mChar, target);
            mCharSetVelocityMethod.invoke(mChar, new Vector3f(0.0f, 0.0f, 0.0f));
            if (player != null) {
                player.setPos(target.x, target.y, target.z);
                player.setDeltaMovement(Vec3.ZERO);
            }
        } catch (Throwable ignored) {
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
            envLastVolField = envCls.getField("lastVol");

            Class<?> remoteCls = Class.forName("com.dylanpdx.retro64.RemoteMCharHandler");
            getIsMCharMethod = remoteCls.getMethod("getIsMChar", Player.class);
            mCharOnMethod = remoteCls.getMethod("mCharOn", Player.class);
            mCharOffMethod = remoteCls.getMethod("mCharOff", Player.class);

            Class<?> keybindsCls = Class.forName("com.dylanpdx.retro64.Keybinds");
            getMToggleMethod = keybindsCls.getMethod("getMToggle");
            getMMenuMethod = keybindsCls.getMethod("getMMenu");
            getActKeyMethod = keybindsCls.getMethod("getActKey");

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
            surfObjTransformField = surfObjCls.getField("transform");

            Class<?> libSm64Cls = Class.forName("com.dylanpdx.retro64.sm64.libsm64.LibSM64");
            movingSurfacesLoadMethod = libSm64Cls.getMethod("MovingSurfacesLoad", surfObjCls);
            surfaceObjectDeleteMethod = libSm64Cls.getMethod("SurfaceObjectDelete", int.class);
            libSurfaceObjectsField = libSm64Cls.getField("surfaceObjects");
            mCharChangeActionIntMethod = libSm64Cls.getMethod("MCharChangeAction", int.class, int.class);
            mCharChangeStateMethod = libSm64Cls.getMethod("MCharChangeState", int.class, int.class);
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
            mCharDamageMethod = mCharCls.getMethod("damage", int.class, Vec3.class);
            mCharHealMethod = mCharCls.getMethod("heal", byte.class);

            Class<?> stateCls = Class.forName("com.dylanpdx.retro64.sm64.libsm64.SM64MCharState");
            stateActionField = stateCls.getField("action");
            stateHealthField = stateCls.getField("health");
            stateFaceAngleField = stateCls.getField("faceAngle");

            Class<?> libIfaceCls = Class.forName("com.dylanpdx.retro64.sm64.libsm64.Libsm64Library");
            libsm64Instance = libIfaceCls.getField("INSTANCE").get(null);
            stopBgMusicMethod = libIfaceCls.getMethod("sm64_stop_background_music", short.class);
            getCurrentBgMusicMethod = libIfaceCls.getMethod("sm64_get_current_background_music");
            sm64SetVolumeMethod = libIfaceCls.getMethod("sm64_set_volume", float.class);
            surfaceObjectMoveMethod = libIfaceCls.getMethod("sm64_surface_object_move", int.class, xformCls);
            mCharSetAngleMethod = libIfaceCls.getMethod("sm64_mChar_set_angle", int.class, float.class);
            try {
                mCharSetWaterLevelMethod = libIfaceCls.getMethod("sm64_mChar_set_water_level", int.class, int.class);
            } catch (NoSuchMethodException ignored) {
                try {
                    mCharSetWaterLevelMethod = libSm64Cls.getMethod("MCharSetWaterLevel", int.class, int.class);
                } catch (NoSuchMethodException ignored2) {
                }
            }
            try {
                mCharSetGasLevelMethod = libIfaceCls.getMethod("sm64_mChar_set_gas_level", int.class, int.class);
            } catch (NoSuchMethodException ignored) {
            }

            available = true;
            Mario64Mod.LOGGER.info("[mario64_dimension] Retro64 1.2.4 Hybrid A 1:1 bridge ACTIVE!");
        } catch (Throwable t) {
            Mario64Mod.LOGGER.error("[mario64_dimension] Retro64 bridge binding failed: {}", t.getMessage());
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
     * Handles Attack/Destroy keybind (default Left-Click, works with ANY custom keyboard OR mouse binding!)
     * for Opening Intro prompt, Peach's Letter, and Wooden Signpost Dialog Boxes!
     * Space NO LONGER advances signs — strictly matches the Attack/Destroy ([B]) button!
     */
    @SubscribeEvent
    public static void onKeyInput(InputEvent.Key event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null || mc.screen != null || !Sm64Dimension.isMushroomKingdom(mc.level)) {
            return;
        }
        if (event.getAction() != GLFW.GLFW_PRESS) {
            return;
        }
        int key = event.getKey();
        if (key == GLFW.GLFW_KEY_ESCAPE && Sm64CutsceneController.isDialogOpen()) {
            Sm64CutsceneController.closeDialog();
            return;
        }
        // Authentic 1996 SM64 Pause Menu on [P] (when not in a cutscene or dialog!)
        if (key == GLFW.GLFW_KEY_P
                && !Sm64CutsceneController.isInputLocked()
                && !Sm64CutsceneController.isDialogOpen()) {
            mc.setScreen(new Sm64PauseScreen());
            return;
        }
        // Only handle if the user bound Attack/Destroy to a keyboard key
        if (mc.options.keyAttack.matches(key, event.getScanCode())) {
            handleAttackButtonPress();
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onMouseButton(InputEvent.MouseButton.Pre event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null || mc.screen != null || !Sm64Dimension.isMushroomKingdom(mc.level)) {
            return;
        }
        if (event.getAction() != GLFW.GLFW_PRESS) {
            return;
        }
        if (mc.options.keyAttack.matchesMouse(event.getButton())) {
            if (handleAttackButtonPress()) {
                event.setCanceled(true);
            }
        }
    }

    /** Suppress vanilla block-breaking / fist-swing when Left-Clicking as Mario (Attack/Destroy = SM64 [B] Punch!). */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onInteractionKey(InputEvent.InteractionKeyMappingTriggered event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null || !Sm64Dimension.isMushroomKingdom(mc.level)) {
            return;
        }
        if (event.isAttack() && (isRetro64MarioActive() || Sm64CutsceneController.isInputLocked() || Sm64CutsceneController.isDialogOpen())) {
            event.setSwingHand(false);
            event.setCanceled(true);
        }
    }

    /** Zeroes movement input during cutscenes, door animations, sign reading, and tree climbing! */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onMovementInputUpdate(MovementInputUpdateEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || !Sm64Dimension.isMushroomKingdom(mc.level)) {
            return;
        }
        if (Sm64CutsceneController.isInputLocked() || Sm64CutsceneController.isDialogOpen() || isClimbingTree()) {
            event.getInput().forwardImpulse = 0.0f;
            event.getInput().leftImpulse = 0.0f;
            event.getInput().up = false;
            event.getInput().down = false;
            event.getInput().left = false;
            event.getInput().right = false;
            event.getInput().jumping = false;
            event.getInput().shiftKeyDown = false;
        }
    }

    /**
     * Mutes vanilla Minecraft footsteps, water splashes, ambient loops, weather, vanilla music,
     * and the AmbientSounds mod inside Mushroom Kingdom so ONLY authentic 1996 SM64 ROM audio plays!
     */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onPlaySound(PlaySoundEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || !Sm64Dimension.isMushroomKingdom(mc.level) || event.getSound() == null) {
            return;
        }
        ResourceLocation id = event.getSound().getLocation();
        if (id == null) {
            return;
        }
        String ns = id.getNamespace();
        String path = id.getPath();
        if ("ambientsounds".equals(ns)) {
            event.setSound(null);
            return;
        }
        if ("minecraft".equals(ns)) {
            SoundSource src = event.getSound().getSource();
            if (src == SoundSource.AMBIENT || src == SoundSource.WEATHER || src == SoundSource.MUSIC) {
                event.setSound(null);
                return;
            }
            if ((path.startsWith("block.") && path.endsWith(".step"))
                    || path.equals("entity.player.swim")
                    || path.equals("entity.player.splash")
                    || path.equals("entity.player.splash.high_speed")
                    || path.equals("entity.generic.splash")
                    || path.startsWith("ambient.")
                    || path.startsWith("music.")
                    || path.startsWith("weather.")) {
                event.setSound(null);
            }
        }
    }

    /** Returns true if Attack/Destroy press was consumed by an intro prompt, Peach's letter, dialog, signpost, or door. */
    private static boolean handleAttackButtonPress() {
        if (Sm64CutsceneController.isWaitingForIntroStart()) {
            Sm64CutsceneController.confirmIntroStart();
            return true;
        }
        if (Sm64CutsceneController.isShowingPeachLetter()) {
            Sm64CutsceneController.advancePeachLetter();
            return true;
        }
        if (Sm64CutsceneController.isDialogOpen()) {
            Sm64CutsceneController.advanceOrCloseDialog();
            return true;
        }
        if (Sm64CutsceneController.isInputLocked()) {
            return true;
        }
        if (nearestSignpost != null) {
            Sm64CutsceneController.openSignDialog(nearestSignpost.lines());
            return true;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != null && mc.player != null && !mc.player.isSpectator()) {
            // Allow Left-Clicking / [B] talking directly to any friendly Pink Bob-omb Buddy!
            AABB buddyBox = mc.player.getBoundingBox().inflate(2.35, 1.4, 2.35);
            List<BobOmbBuddyEntity> buddies = mc.level.getEntitiesOfClass(BobOmbBuddyEntity.class, buddyBox,
                    b -> b.isAlive() && !b.isRemoved());
            if (!buddies.isEmpty()) {
                buddies.sort(Comparator.comparingDouble(b -> b.distanceToSqr(mc.player)));
                BobOmbBuddyEntity buddy = buddies.get(0);
                if (buddy.distanceToSqr(mc.player) <= 2.55 * 2.55) {
                    Sm64CutsceneController.openDialog(buddy.getDialogLines());
                    if (buddy.getDialogId() == BobOmbBuddyEntity.DIALOG_CANNON) {
                        String courseId = Sm64StageRegistry.detectStage(mc.player.position()).id();
                        Sm64Network.sendToServer(new Sm64ActSelectPacket(
                                Sm64ActSelectPacket.C2S_UNLOCK_COURSE_CANNONS, 0, courseId));
                    }
                    return true;
                }
            }
            // Allow Left-Clicking / [B] talking directly to any Peach's Castle Grand Lobby Toad!
            AABB toadBox = mc.player.getBoundingBox().inflate(2.35, 1.4, 2.35);
            List<ToadEntity> toads = mc.level.getEntitiesOfClass(ToadEntity.class, toadBox,
                    t -> t.isAlive() && !t.isRemoved());
            if (!toads.isEmpty()) {
                toads.sort(Comparator.comparingDouble(t -> t.distanceToSqr(mc.player)));
                ToadEntity toad = toads.get(0);
                if (toad.distanceToSqr(mc.player) <= 2.55 * 2.55) {
                    Sm64CutsceneController.openDialog(toad.getDialogLines(ClientSm64State.getStarCount()));
                    Sm64Network.sendToServer(new Sm64ActSelectPacket(
                            Sm64ActSelectPacket.C2S_TOAD_TALK, toad.getToadIndex(), "lobby"));
                    return true;
                }
            }
            // Allow Left-Clicking / [B] interacting directly with any nearby Castle or Star Door!
            AABB doorBox = mc.player.getBoundingBox().inflate(2.35, 1.4, 2.35);
            List<Sm64DoorEntity> doors = mc.level.getEntitiesOfClass(Sm64DoorEntity.class, doorBox,
                    d -> d.isAlive() && !d.isRemoved());
            if (!doors.isEmpty()) {
                doors.sort(Comparator.comparingDouble(d -> d.distanceToSqr(mc.player)));
                Sm64DoorEntity nearest = doors.get(0);
                if (nearest.distanceToSqr(mc.player) <= 2.65 * 2.65) {
                    Sm64Network.sendToServer(Sm64DoorPacket.interactRequest(nearest.getId()));
                    return true;
                }
            }
        }
        return false;
    }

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
            ModCompatBridges.suppressConflictingModKeys();
        } else {
            ModCompatBridges.tickOutsideMushroomKingdom();
            climbingTreeWorldPos = null;
            overrideAnimId = -1;
            lastSentOverrideAnimId = -1;
            wingCapTicksRemaining = 0;
            nearestSignpost = null;
            Sm64MarioRendererFix.clearRemoteAnimOverrides();
            Sm64CutsceneController.resetAll();
        }

        ensureInit();
        if (!available) {
            return;
        }

        try {
            if (!inMk) {
                suppressKey((KeyMapping) getMToggleMethod.invoke(null));
                suppressKey((KeyMapping) getMMenuMethod.invoke(null));
                if (attackMirroredToAct) {
                    KeyMapping actKey = (KeyMapping) getActKeyMethod.invoke(null);
                    if (actKey != null) {
                        actKey.setDown(false);
                    }
                    attackMirroredToAct = false;
                }
                // ALWAYS clear dynamic & static libsm64 surface objects BEFORE calling mCharOff!
                Sm64DynamicCollision.clearAll();
                if (loadedSurfaceObjectId >= 0) {
                    unloadActiveCollisionMesh();
                }
                if (Boolean.TRUE.equals(getIsMCharMethod.invoke(null, player))) {
                    mCharOffMethod.invoke(null, player);
                }
                if (currentMusicSeqId >= 0) {
                    stopBackgroundMusic();
                }
            } else {
                suppressKey((KeyMapping) getMToggleMethod.invoke(null));
                boolean spectatorOrFlying = player.isSpectator() || player.getAbilities().flying;
                if (spectatorOrFlying) {
                    // Spectator crash guard: NEVER load or hold libsm64 collision handles while in Spectator / Flying!
                    Sm64DynamicCollision.clearAll();
                    if (loadedSurfaceObjectId >= 0) {
                        unloadActiveCollisionMesh();
                    }
                    overrideAnimId = -1;
                    climbingTreeWorldPos = null;
                    if (Boolean.TRUE.equals(getIsMCharMethod.invoke(null, player))) {
                        mCharOffMethod.invoke(null, player);
                    }
                    return;
                }

                KeyMapping actKey = (KeyMapping) getActKeyMethod.invoke(null);
                boolean locked = Sm64CutsceneController.isInputLocked() || Sm64CutsceneController.isDialogOpen();
                if (locked) {
                    suppressKey(actKey);
                    attackMirroredToAct = false;
                } else if (mc.screen == null && actKey != null) {
                    // Mirror Minecraft's Attack/Destroy button (default Left-Click) directly into SM64's [B] Punch/Kick/Grab/Throw!
                    boolean attackHeld = mc.options.keyAttack.isDown() && nearestSignpost == null;
                    if (attackHeld) {
                        actKey.setDown(true);
                        attackMirroredToAct = true;
                    } else if (attackMirroredToAct) {
                        actKey.setDown(false);
                        attackMirroredToAct = false;
                    }
                }
                if (isLibInitialized()) {
                    Sm64StageRegistry.StageDef stage = Sm64StageRegistry.detectStage(player.getX(), player.getZ());
                    ensureStageCollisionLoaded(stage);
                }
            }
        } catch (Throwable ignored) {
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onClientTickPost(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        // Always sync SM64 audio volume EVEN while paused on Options -> Music & Sounds (fixes max-volume bug when muted!)
        ensureInit();
        if (available && isLibInitialized()) {
            syncAudioVolume(mc);
        }
        if (player == null || mc.level == null || mc.isPaused()) {
            return;
        }
        if (!Sm64Dimension.isMushroomKingdom(mc.level)) {
            return;
        }

        Sm64CutsceneController.tick();

        if (!available || !isLibInitialized()) {
            ModCompatBridges.tickInsideMushroomKingdom(false, 0);
            return;
        }

        try {
            Sm64StageRegistry.StageDef stage = Sm64StageRegistry.detectStage(player.getX(), player.getZ());
            boolean canBeMario = !player.getAbilities().flying
                    && !player.isSpectator()
                    && !(player.getVehicle() instanceof LaunchCannonEntity);
            boolean isMario = Boolean.TRUE.equals(getIsMCharMethod.invoke(null, player));

            if (canBeMario) {
                ensureStageCollisionLoaded(stage);
            } else {
                // Spectator / Flying / Cannon safety: release all libsm64 surfaces BEFORE mCharOff!
                Sm64DynamicCollision.clearAll();
                if (loadedSurfaceObjectId >= 0) {
                    unloadActiveCollisionMesh();
                }
            }

            if (canBeMario && !isMario) {
                if (autoEnableCooldown > 0) {
                    autoEnableCooldown--;
                } else {
                    mCharOnMethod.invoke(null, player);
                    autoEnableCooldown = 10;
                    Object selfMChar = envSelfMCharField.get(null);
                    if (selfMChar != null) {
                        mCharTeleportVec3Method.invoke(selfMChar, player.position());
                    }
                }
            } else if (!canBeMario && isMario) {
                mCharOffMethod.invoke(null, player);
                climbingTreeWorldPos = null;
                overrideAnimId = -1;
            }

            Object selfMChar = envSelfMCharField.get(null);
            int curAction = 0;
            if (canBeMario && isMario && selfMChar != null) {
                Object state = mCharStateField.get(selfMChar);
                if (state != null) {
                    curAction = stateActionField.getInt(state);
                    cachedMarioAction = curAction;
                    checkSm64FatalHealth(state, selfMChar);
                }
                updateNativeWaterAndGasLevel(player, stage, selfMChar);
                updateWingCapTimer(selfMChar);
                spawnSwimmingBubbles(mc, player, curAction);
                pollMarioActionInteractions(curAction);
                updateTreeClimbing(mc, player, stage, selfMChar);
                updateNativeAnimOverrides(mc, player);
                updateNearestSignpost(player, stage);
            } else {
                cachedMarioAction = 0;
                climbingTreeWorldPos = null;
                overrideAnimId = -1;
                if (lastSentOverrideAnimId >= 0) {
                    lastSentOverrideAnimId = -1;
                    Sm64Network.sendToServer(new Sm64AnimSyncPacket(player.getId(), (short) -1, (short) 0, (short) 0));
                }
                nearestSignpost = null;
            }

            ModCompatBridges.tickInsideMushroomKingdom(isMario && selfMChar != null, curAction);
            if (!Sm64CutsceneController.isIntroActive()) {
                updateStageMusic(mc, player, stage);
            }
        } catch (Throwable ignored) {
        }
    }

    /** Emits authentic 1996 SM64 ROM underwater bubbles whenever Mario is swimming inside Peach's Castle moat! */
    private static void spawnSwimmingBubbles(Minecraft mc, LocalPlayer player, int curAction) {
        if ((curAction & ACT_GROUP_MASK) != ACT_GROUP_SUBMERGED) {
            return;
        }
        int interval = player.getDeltaMovement().lengthSqr() > 0.008 ? 3 : 6;
        if (player.tickCount % interval != 0) {
            return;
        }
        Sm64ParticleManager.spawnBurst(
                Sm64ParticlePacket.WATER_BUBBLE,
                player.getX(), player.getY() + 0.65, player.getZ(),
                2, 0.45f, 0.85f, 0xE8F8FF
        );
    }

    /** Enforces exact SM64 fatal health (< 256 = 0x0100 -> clean exit back to Castle with full 2176 HP!). */
    private static void checkSm64FatalHealth(Object state, Object selfMChar) {
        try {
            if (deathRespawnCooldown > 0) {
                deathRespawnCooldown--;
                return;
            }
            int rawHealth = stateHealthField.getShort(state) & 0xFFFF;
            if (rawHealth < 0x0100) {
                deathRespawnCooldown = 50;
                climbingTreeWorldPos = null;
                wingCapTicksRemaining = 0;
                mCharHealMethod.invoke(selfMChar, (byte) 32); // 32 * 64 HP = full 2048+ heal!
                playRomSound("SOUND_MCHAR_WAAAOOOW");
                Sm64Network.sendToServer(new Sm64ActSelectPacket(Sm64ActSelectPacket.C2S_MARIO_DIED_EXIT, 0));
            }
        } catch (Throwable ignored) {
        }
    }

    /**
     * Interactive 1996 SM64 Bubbly Tree Climbing + Tree-Top Balance & Backflip off Top!
     * Jumping into any bubbly tree trunk latches Mario onto it; W/S climbs up/down with real N64
     * tree climb SFX, A/D spins around the trunk, climbing to the top holds balance, and Space
     * launches Mario in an authentic spinning Backflip off the top!
     */
    private static void updateTreeClimbing(Minecraft mc, LocalPlayer player, Sm64StageRegistry.StageDef stage, Object selfMChar) {
        if (treeRegrabCooldown > 0) {
            treeRegrabCooldown--;
        }
        if (climbSoundCooldown > 0) {
            climbSoundCooldown--;
        }
        if (Sm64CutsceneController.isDialogOpen() || Sm64CutsceneController.isIntroActive() || mc.screen != null) {
            return;
        }

        try {
            if (climbingTreeWorldPos == null) {
                boolean airborne = !player.onGround() || (cachedMarioAction & ACT_GROUP_MASK) == 0x00000080;
                if (treeRegrabCooldown > 0 || !airborne) {
                    return;
                }
                Sm64LevelObjects.ZoneObjects objs = Sm64LevelObjects.getForStage(stage);
                for (Sm64LevelObjects.TreeSpot tree : objs.trees()) {
                    Vec3 tw = tree.worldPos(stage);
                    double dx = player.getX() - tw.x;
                    double dz = player.getZ() - tw.z;
                    double hDist = Math.hypot(dx, dz);
                    double relY = player.getY() - tw.y;
                    if (hDist < 0.96 && relY >= 0.25 && relY <= TREE_TOP_HEIGHT) {
                        climbingTreeWorldPos = tw;
                        climbHeight = Mth.clamp((float) relY, 0.55f, TREE_TOP_HEIGHT);
                        climbAngle = (float) Math.atan2(dz, dx);
                        playRomSound("SOUND_ACTION_CLIMB_UP_TREE");
                        break;
                    }
                }
                return;
            }

            // Currently latched onto a bubbly tree trunk!
            boolean up = mc.options.keyUp.isDown();
            boolean down = mc.options.keyDown.isDown();
            boolean left = mc.options.keyLeft.isDown();
            boolean right = mc.options.keyRight.isDown();
            boolean jump = mc.options.keyJump.isDown();
            boolean sneak = mc.options.keyShift.isDown();

            if (jump) {
                boolean atTop = climbHeight >= TREE_TOP_HEIGHT - 0.15f;
                float outX = Mth.cos(climbAngle);
                float outZ = Mth.sin(climbAngle);
                climbingTreeWorldPos = null;
                treeRegrabCooldown = 16;

                int id = mCharIdField.getInt(selfMChar);
                mCharChangeActionIntMethod.invoke(null, id, ACT_BACKFLIP);
                if (atTop) {
                    // Authentic high spinning handstand flip off the top of the tree!
                    mCharSetVelocityMethod.invoke(selfMChar, new Vector3f(outX * 0.28f, 0.72f, outZ * 0.28f));
                    throwBurstAnimId = ANIM_HANDSTAND_JUMP;
                    throwBurstLoopEnd = 36;
                    throwBurstTicks = 12;
                    overrideAnimFrame = 0.0f;
                    playRomSound("SOUND_MCHAR_YAHOO_WAHA_YIPPEE");
                } else {
                    mCharSetVelocityMethod.invoke(selfMChar, new Vector3f(outX * 0.36f, 0.48f, outZ * 0.36f));
                    playRomSound("SOUND_MCHAR_HOO");
                }
                return;
            }

            if (sneak) {
                climbingTreeWorldPos = null;
                treeRegrabCooldown = 12;
                return;
            }

            if (up) {
                climbHeight = Math.min(TREE_TOP_HEIGHT, climbHeight + 0.14f);
                if (climbHeight < TREE_TOP_HEIGHT - 0.05f && climbSoundCooldown == 0) {
                    playRomSound("SOUND_ACTION_CLIMB_UP_TREE");
                    climbSoundCooldown = 8;
                }
            } else if (down) {
                climbHeight -= 0.17f;
                if (climbSoundCooldown == 0) {
                    playRomSound("SOUND_ACTION_CLIMB_DOWN_TREE");
                    climbSoundCooldown = 7;
                }
                if (climbHeight < 0.25f) {
                    climbingTreeWorldPos = null;
                    treeRegrabCooldown = 10;
                    return;
                }
            }
            if (left) {
                climbAngle -= 0.11f;
            } else if (right) {
                climbAngle += 0.11f;
            }

            // Lock Mario smoothly on the trunk cylinder (outside trunk collision!) or perched atop the crown!
            Vec3 target = getTreeClimbTargetPos();
            if (target != null) {
                setMarioFaceAngle(getTreeClimbFaceRad());
                mCharTeleportVec3Method.invoke(selfMChar, target);
                mCharSetVelocityMethod.invoke(selfMChar, new Vector3f(0.0f, 0.0f, 0.0f));
                player.setPos(target.x, target.y, target.z);
                player.setDeltaMovement(Vec3.ZERO);
            }
        } catch (Throwable ignored) {
        }
    }

    /**
     * Drives authentic 1996 SM64 skeletal animations natively through stock Retro64's MChar.animUpdate()
     * (cross-platform macOS ARM64/x64, Windows & Linux — ZERO custom C fork required!):
     *  - Tree/pole hugging (`0x05` CLIMB_UP_POLE / `0x0D` IDLE_ON_POLE)
     *  - Tree-top handstand & handstand flip (`0x09` HANDSTAND_IDLE / `0x0A` HANDSTAND_JUMP)
     *  - Carrying & throwing King Bob-omb (`0x7D` IDLE_HEAVY / `0xBB` WALK_HEAVY / `0xB9` HEAVY_THROW)
     *  - Carrying & throwing Bob-ombs (`0x3F` IDLE_LIGHT / `0x16` WALK_LIGHT / `0x52` THROW_LIGHT)
     */
    private static void updateNativeAnimOverrides(Minecraft mc, LocalPlayer player) {
        boolean carryingHeavy = false;
        boolean carryingLight = false;
        if (mc.level != null) {
            AABB carryBox = player.getBoundingBox().inflate(3.5, 4.5, 3.5);
            int pid = player.getId();
            if (!mc.level.getEntitiesOfClass(KingBobOmbEntity.class, carryBox, k -> k.getHolderId() == pid).isEmpty()) {
                carryingHeavy = true;
            }
            if (!mc.level.getEntitiesOfClass(BobOmbEntity.class, carryBox, b -> b.getHolderId() == pid).isEmpty()) {
                carryingLight = true;
            }
        }

        // Detect just-thrown transition -> fire exact 1996 SM64 throw skeletal burst!
        if (wasCarryingHeavy && !carryingHeavy) {
            throwBurstAnimId = ANIM_HEAVY_THROW;
            throwBurstLoopEnd = 25;
            throwBurstTicks = 16;
            overrideAnimFrame = 0.0f;
            playRomSound("SOUND_MCHAR_SO_LONGA_BOWSER");
        } else if (wasCarryingLight && !carryingLight) {
            throwBurstAnimId = ANIM_THROW_LIGHT_OBJECT;
            throwBurstLoopEnd = 11;
            throwBurstTicks = 9;
            overrideAnimFrame = 0.0f;
            playRomSound("SOUND_MCHAR_WAH2");
        }
        wasCarryingHeavy = carryingHeavy;
        wasCarryingLight = carryingLight;

        float faceRad = getMarioFaceAngle();

        if (climbingTreeWorldPos != null) {
            throwBurstTicks = 0;
            boolean atTop = climbHeight >= TREE_TOP_HEIGHT - 0.15f;
            boolean climbingVert = mc.options.keyUp.isDown() || mc.options.keyDown.isDown();
            short desired = atTop ? ANIM_HANDSTAND_IDLE : (climbingVert ? ANIM_CLIMB_UP_POLE : ANIM_IDLE_ON_POLE);
            int loopEnd = atTop ? 52 : (climbingVert ? 90 : 112);
            if (overrideAnimId != desired) {
                overrideAnimId = desired;
                overrideAnimFrame = 0.0f;
            } else {
                float step = climbingVert ? (mc.options.keyDown.isDown() ? 1.8f : 2.2f) : 1.35f;
                overrideAnimFrame = (overrideAnimFrame + step) % loopEnd;
            }
            float trunkYaw = (float) Math.atan2(-Mth.cos(climbAngle), -Mth.sin(climbAngle));
            overrideAnimYaw = (short) Math.round(trunkYaw * (32768.0 / Math.PI));
            syncLocalAnimToMultiplayer(player);
            return;
        }

        if (throwBurstTicks > 0 && throwBurstAnimId >= 0) {
            throwBurstTicks--;
            overrideAnimId = throwBurstAnimId;
            overrideAnimFrame = Math.min(throwBurstLoopEnd - 1, overrideAnimFrame + 1.5f);
            overrideAnimYaw = (short) Math.round(faceRad * (32768.0 / Math.PI));
            if (throwBurstTicks == 0) {
                throwBurstAnimId = -1;
            }
            syncLocalAnimToMultiplayer(player);
            return;
        }

        if (carryingHeavy || carryingLight) {
            boolean moving = Math.hypot(player.getX() - player.xo, player.getZ() - player.zo) > 0.025
                    || mc.options.keyUp.isDown() || mc.options.keyDown.isDown()
                    || mc.options.keyLeft.isDown() || mc.options.keyRight.isDown();
            short desired;
            int loopEnd;
            if (carryingHeavy) {
                desired = moving ? ANIM_WALK_WITH_HEAVY_OBJ : ANIM_IDLE_HEAVY_OBJ;
                loopEnd = moving ? 97 : 40;
            } else {
                desired = moving ? ANIM_WALK_WITH_LIGHT_OBJ : ANIM_IDLE_WITH_LIGHT_OBJ;
                loopEnd = moving ? 100 : 61;
            }
            if (overrideAnimId != desired) {
                overrideAnimId = desired;
                overrideAnimFrame = 0.0f;
            } else {
                overrideAnimFrame = (overrideAnimFrame + (moving ? 2.4f : 1.3f)) % loopEnd;
            }
            overrideAnimYaw = (short) Math.round(faceRad * (32768.0 / Math.PI));
            syncLocalAnimToMultiplayer(player);
            return;
        }

        overrideAnimId = -1;
        syncLocalAnimToMultiplayer(player);
    }

    /** Broadcasts local native MChar.animUpdate() skeletal overrides so friends see tree-climbing, handstands & King Bob-omb throws! */
    private static void syncLocalAnimToMultiplayer(LocalPlayer player) {
        if (overrideAnimId != lastSentOverrideAnimId) {
            lastSentOverrideAnimId = overrideAnimId;
            animSyncTickCounter = 0;
            Sm64Network.sendToServer(new Sm64AnimSyncPacket(
                    player.getId(), overrideAnimId, getOverrideAnimFrame(), overrideAnimYaw));
        } else if (overrideAnimId >= 0) {
            animSyncTickCounter++;
            if (animSyncTickCounter >= 3) {
                animSyncTickCounter = 0;
                Sm64Network.sendToServer(new Sm64AnimSyncPacket(
                        player.getId(), overrideAnimId, getOverrideAnimFrame(), overrideAnimYaw));
            }
        }
    }

    private static void updateNearestSignpost(LocalPlayer player, Sm64StageRegistry.StageDef stage) {
        Sm64LevelObjects.ZoneObjects objs = Sm64LevelObjects.getForStage(stage);
        Sm64LevelObjects.Signpost best = null;
        double bestDistSq = 2.35 * 2.35;
        for (Sm64LevelObjects.Signpost s : objs.signposts()) {
            double dSq = player.position().distanceToSqr(s.worldPos(stage));
            if (dSq < bestDistSq) {
                bestDistSq = dSq;
                best = s;
            }
        }
        nearestSignpost = best;
        if (best == null) {
            Sm64CutsceneController.closeSignDialogIfOpen();
        }
    }

    @SubscribeEvent
    public static void onClientDisconnect(ClientPlayerNetworkEvent.LoggingOut event) {
        Sm64DynamicCollision.clearAll();
        unloadActiveCollisionMesh();
        stopBackgroundMusic();
        ModCompatBridges.tickOutsideMushroomKingdom();
        Sm64MarioRendererFix.clearRemoteAnimOverrides();
        Sm64CutsceneController.resetAll();
        climbingTreeWorldPos = null;
        overrideAnimId = -1;
        lastSentOverrideAnimId = -1;
        wingCapTicksRemaining = 0;
        wasCarryingHeavy = false;
        wasCarryingLight = false;
        throwBurstTicks = 0;
        nearestSignpost = null;
        prevMarioAction = 0;
        cachedMarioAction = 0;
        attackMirroredToAct = false;
        autoEnableCooldown = 0;
        lastAppliedAudioVol = -1.0f;
    }

    public static void ensureStageCollisionLoaded(Sm64StageRegistry.StageDef stage) {
        if (stage == loadedStage && loadedSurfaceObjectId >= 0) {
            return;
        }
        ensureInit();
        if (!available || !isLibInitialized()) {
            return;
        }

        unloadActiveCollisionMesh();
        Sm64BinaryMesh mesh = Sm64BinaryMesh.getLevelMesh(stage.meshId());
        if (mesh == null || mesh.colTris.length == 0) {
            return;
        }

        try {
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
                    (float) (stage.origin().x * Sm64Dimension.SM64_SCALE),
                    (float) (stage.origin().y * Sm64Dimension.SM64_SCALE),
                    (float) (stage.origin().z * Sm64Dimension.SM64_SCALE)
            };
            float[] rot = new float[]{0.0f, 0.0f, 0.0f};
            Object xform = objectTransformCtor.newInstance(pos, rot);
            Object surfObj = surfaceObjectCtor.newInstance(xform, validCount, ptr);

            int handle = (Integer) movingSurfacesLoadMethod.invoke(null, surfObj);
            loadedSurfaceObjectId = handle;
            loadedStage = stage;
            activeSurfaceArrayRef = arr;
            activeSurfaceObjectRef = surfObj;
            Mario64Mod.LOGGER.info("[mario64_dimension] Loaded {} exact 1:1 N64 collision triangles for {} (handle={})",
                    validCount, stage.displayName(), handle);
        } catch (Throwable t) {
            Mario64Mod.LOGGER.error("[mario64_dimension] Failed to inject N64 collision into libsm64 for {}: {}",
                    stage.meshId(), t.getMessage());
        }
    }

    private static boolean isSurfaceHandleAlive(int handle) {
        if (handle < 0 || !available || !isLibInitialized()) {
            return false;
        }
        if (libSurfaceObjectsField != null) {
            try {
                Object mapObj = libSurfaceObjectsField.get(null);
                if (mapObj instanceof Map<?, ?> map) {
                    return map.containsKey(handle);
                }
            } catch (Throwable ignored) {
                return false;
            }
        }
        return true;
    }

    private static void unloadActiveCollisionMesh() {
        if (isSurfaceHandleAlive(loadedSurfaceObjectId)) {
            try {
                surfaceObjectDeleteMethod.invoke(null, loadedSurfaceObjectId);
            } catch (Throwable ignored) {
            }
        }
        loadedSurfaceObjectId = -1;
        loadedStage = null;
        activeSurfaceArrayRef = null;
        activeSurfaceObjectRef = null;
    }

    private static short sanitizeSurfaceType(short raw) {
        return switch (raw) {
            case SURFACE_BURNING -> SURFACE_BURNING;
            case SURFACE_HANGABLE -> SURFACE_HANGABLE;
            case SURFACE_SLOW -> SURFACE_SLOW;
            case SURFACE_VERY_SLIPPERY -> SURFACE_VERY_SLIPPERY;
            case SURFACE_SLIPPERY, SURFACE_NOISE_SLIPPERY -> SURFACE_SLIPPERY;
            case SURFACE_NOISE_DEFAULT -> SURFACE_DEFAULT;
            case SURFACE_NOT_SLIPPERY -> SURFACE_NOT_SLIPPERY;
            case SURFACE_SHALLOW_QUICKSAND, SURFACE_DEEP_QUICKSAND, SURFACE_INSTANT_QUICKSAND,
                 SURFACE_DEEP_MOVING_QUICKSAND, SURFACE_SHALLOW_MOVING_QUICKSAND,
                 SURFACE_QUICKSAND, SURFACE_MOVING_QUICKSAND -> raw;
            case SURFACE_HARD_SLIPPERY, SURFACE_HARD_VERY_SLIPPERY, SURFACE_HARD_NOT_SLIPPERY -> raw;
            case SURFACE_VERTICAL_WIND -> SURFACE_VERTICAL_WIND;
            default -> SURFACE_DEFAULT;
        };
    }

    private static void pollMarioActionInteractions(int action) {
        if (groundPoundPacketCooldown > 0) {
            groundPoundPacketCooldown--;
        }
        // Notify server the instant a Ground Pound starts so Goombas NEVER damage Mario while descending!
        if (action == ACT_GROUND_POUND && prevMarioAction != ACT_GROUND_POUND) {
            Sm64Network.sendToServer(new Sm64MovePacket(Sm64MovePacket.ACTION_GROUND_POUND_START, 0, -1, 0));
        }
        boolean landedGroundPound = (action == ACT_GROUND_POUND_LAND && prevMarioAction != ACT_GROUND_POUND_LAND)
                || (prevMarioAction == ACT_GROUND_POUND && action != ACT_GROUND_POUND && action != ACT_GROUND_POUND_LAND);

        if (landedGroundPound && groundPoundPacketCooldown == 0) {
            Sm64Network.sendToServer(new Sm64MovePacket(Sm64MovePacket.ACTION_GROUND_POUND_LAND, 0, -1, 0));
            ClientSm64State.triggerMoveBadge("GROUND POUND!", 0xFF6B35);
            groundPoundPacketCooldown = 8;
        } else if ((action == ACT_PUNCHING || action == ACT_MOVE_PUNCHING || action == ACT_JUMP_KICK
                || action == ACT_DIVE || action == ACT_DIVE_SLIDE) && prevMarioAction != action) {
            if (nearestSignpost != null && !Sm64CutsceneController.isDialogOpen()) {
                // Classic SM64: punching next to a wooden signpost reads it!
                Sm64CutsceneController.openSignDialog(nearestSignpost.lines());
            } else if (groundPoundPacketCooldown == 0) {
                Sm64Network.sendToServer(new Sm64MovePacket(Sm64MovePacket.ACTION_PUNCH_HIT, 0, 0, 0));
                groundPoundPacketCooldown = 6;
            }
        }
        prevMarioAction = action;
    }

    /**
     * Synchronizes libsm64's master audio volume directly with Minecraft's Master & Music volume sliders!
     * Fixes TWO upstream Retro64 bugs:
     *  1. SM64EnvManager.lastVol defaults to 0.0f while libsm64 starts at 1.0f, so muted audio stayed at 100%!
     *  2. SM64EnvManager.updateVol() only checked MASTER * PLAYERS (ignoring SoundSource.MUSIC!) and didn't run while paused!
     */
    public static void syncAudioVolume(Minecraft mc) {
        if (!available || !isLibInitialized() || sm64SetVolumeMethod == null || mc == null || mc.options == null) {
            return;
        }
        try {
            float master = mc.options.getSoundSourceVolume(SoundSource.MASTER);
            float music = mc.options.getSoundSourceVolume(SoundSource.MUSIC);
            float players = mc.options.getSoundSourceVolume(SoundSource.PLAYERS);
            boolean inMk = mc.level != null && Sm64Dimension.isMushroomKingdom(mc.level);

            if (inMk && (master <= 0.001f || music <= 0.001f) && currentMusicSeqId >= 0) {
                stopBackgroundMusic();
            }

            float targetVol;
            if (!inMk) {
                targetVol = master * players;
            } else if (master <= 0.001f) {
                targetVol = 0.0f;
            } else if (currentMusicSeqId >= 0) {
                // Stage BGM or Fanfare is actively playing: respond directly to Master * Music!
                targetVol = master * music;
            } else {
                // No BGM playing (e.g. quiet Courtyard or Music=0%): scale Mario SFX cleanly by Master * Players!
                targetVol = master * players;
            }
            targetVol = Mth.clamp(targetVol, 0.0f, 1.0f);

            // Prevent Retro64's own SM64EnvManager.updateVol() from clobbering our Music-aware volume!
            if (envLastVolField != null) {
                envLastVolField.setFloat(null, master * players);
            }
            if (Math.abs(targetVol - lastAppliedAudioVol) > 0.001f) {
                sm64SetVolumeMethod.invoke(libsm64Instance, targetVol);
                lastAppliedAudioVol = targetVol;
            }
        } catch (Throwable ignored) {
        }
    }

    private static void updateStageMusic(Minecraft mc, LocalPlayer player, Sm64StageRegistry.StageDef stage) {
        if (mc.options != null) {
            float master = mc.options.getSoundSourceVolume(SoundSource.MASTER);
            float music = mc.options.getSoundSourceVolume(SoundSource.MUSIC);
            if (master <= 0.001f || music <= 0.001f) {
                if (currentMusicSeqId >= 0) {
                    stopBackgroundMusic();
                }
                if (musicHoldTicks > 0) {
                    musicHoldTicks--;
                }
                return;
            }
        }
        if (musicHoldTicks > 0) {
            musicHoldTicks--;
            return;
        }

        String desiredSeq = stage.bgmSeqId();
        if ("bob".equals(stage.id())) {
            AABB bossCheck = player.getBoundingBox().inflate(26.0, 14.0, 26.0);
            List<KingBobOmbEntity> bosses = mc.level.getEntitiesOfClass(KingBobOmbEntity.class, bossCheck,
                    b -> b.isAlive() && !b.isRemoved());
            if (!bosses.isEmpty()) {
                desiredSeq = "SEQ_EVENT_BOSS";
            }
        }

        if (desiredSeq == null || desiredSeq.isEmpty()) {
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
                syncAudioVolume(mc);
            } catch (Throwable ignored) {
            }
        }
    }

    /** Applies exact 1996 SM64 wedge damage or coin healing (+/- 64 HP/frame inside libsm64!). */
    public static void applySm64HealthDelta(int wedgesDelta, Vec3 srcPos) {
        ensureInit();
        if (!available || !isLibInitialized()) {
            return;
        }
        try {
            Object selfMChar = envSelfMCharField.get(null);
            if (selfMChar == null) {
                return;
            }
            if (wedgesDelta > 0) {
                // Exact SM64 healCounter math: +64 HP/tick -> 4 ticks = 256 HP = 1 full Power Meter wedge!
                mCharHealMethod.invoke(selfMChar, (byte) Math.min(32, wedgesDelta * 4));
            } else if (wedgesDelta < 0) {
                mCharDamageMethod.invoke(selfMChar, Math.min(8, -wedgesDelta), srcPos);
            }
        } catch (Throwable ignored) {
        }
    }

    /** Directly sets Mario's exact SM64 action hex state (e.g. ACT_IDLE, ACT_EMERGE_FROM_PIPE, ACT_EXIT_AIRBORNE). */
    public static void setMarioAction(int actionHex) {
        ensureInit();
        if (!available || !isLibInitialized()) {
            return;
        }
        try {
            Object selfMChar = envSelfMCharField.get(null);
            if (selfMChar != null) {
                int id = mCharIdField.getInt(selfMChar);
                mCharChangeActionIntMethod.invoke(null, id, actionHex);
            }
        } catch (Throwable ignored) {
        }
    }

    /** Directly sets Mario's facing angle in radians (used so Mario faces the camera in Star Get & Door animations!). */
    public static void setMarioFaceAngle(float angleRad) {
        ensureInit();
        if (!available || !isLibInitialized() || mCharSetAngleMethod == null) {
            return;
        }
        try {
            Object selfMChar = envSelfMCharField.get(null);
            if (selfMChar != null) {
                int id = mCharIdField.getInt(selfMChar);
                mCharSetAngleMethod.invoke(libsm64Instance, id, angleRad);
            }
        } catch (Throwable ignored) {
        }
    }

    public static int getMarioAction() {
        return cachedMarioAction;
    }

    public static float getMarioFaceAngle() {
        ensureInit();
        if (!available || !isLibInitialized()) {
            return 0.0f;
        }
        try {
            Object selfMChar = envSelfMCharField.get(null);
            if (selfMChar != null) {
                Object state = mCharStateField.get(selfMChar);
                if (state != null) {
                    return stateFaceAngleField.getFloat(state);
                }
            }
        } catch (Throwable ignored) {
        }
        return 0.0f;
    }

    public static boolean isDynamicCollisionReady() {
        ensureInit();
        return available && isLibInitialized() && surfaceObjectMoveMethod != null;
    }

    public static DynamicSurfaceHandle createDynamicSurfaceObject(
            List<Sm64BinaryMesh.ColTri> tris, Vec3 worldPos, float rxDeg, float ryDeg, float rzDeg) {
        if (!isDynamicCollisionReady() || tris == null || tris.isEmpty()) {
            return null;
        }
        try {
            int count = tris.size();
            Object proto = sm64SurfaceClass.getDeclaredConstructor().newInstance();
            Object arr = surfaceToArrayMethod.invoke(proto, count);
            for (int i = 0; i < count; i++) {
                Sm64BinaryMesh.ColTri ct = tris.get(i);
                Object surf = Array.get(arr, i);
                surfaceTypeField.setShort(surf, sanitizeSurfaceType(ct.type()));
                surfaceForceField.setShort(surf, (short) 0);
                surfaceTerrainField.setShort(surf, ct.terrain());
                surfaceVerticesField.set(surf, ct.verts());
                surfaceWriteMethod.invoke(surf);
            }
            Object first = Array.get(arr, 0);
            surfaceWriteMethod.invoke(first);
            Object ptr = surfaceGetPointerMethod.invoke(first);

            float[] pos = new float[]{
                    (float) (worldPos.x * Sm64Dimension.SM64_SCALE),
                    (float) (worldPos.y * Sm64Dimension.SM64_SCALE),
                    (float) (worldPos.z * Sm64Dimension.SM64_SCALE)
            };
            float[] rot = new float[]{rxDeg, ryDeg, rzDeg};
            Object xform = objectTransformCtor.newInstance(pos, rot);
            Object surfObj = surfaceObjectCtor.newInstance(xform, count, ptr);
            int handle = (Integer) movingSurfacesLoadMethod.invoke(null, surfObj);
            return new DynamicSurfaceHandle(handle, arr, surfObj);
        } catch (Throwable t) {
            return null;
        }
    }

    /** Grants Mario the authentic 1996 SM64 Wing Cap natively inside libsm64 for 40 seconds! */
    public static void activateWingCap() {
        activateWingCap(false);
    }

    /**
     * Grants Mario the authentic 1996 SM64 Wing Cap for 40 seconds; when entering Tower of the Wing Cap
     * (startFlying = true), launches Mario straight into ACT_FLYING gliding toward the central tower!
     */
    public static void activateWingCap(boolean startFlying) {
        ensureInit();
        if (!available || !isLibInitialized() || mCharChangeStateMethod == null) {
            return;
        }
        try {
            Object selfMChar = envSelfMCharField.get(null);
            if (selfMChar != null) {
                int id = mCharIdField.getInt(selfMChar);
                wingCapTicksRemaining = WING_CAP_DURATION_TICKS;
                mCharChangeStateMethod.invoke(null, id, MCHAR_NORMAL_CAP | MCHAR_WING_CAP | MCHAR_CAP_ON_HEAD);
                if (startFlying) {
                    if (mCharSetAngleMethod != null) {
                        mCharSetAngleMethod.invoke(libsm64Instance, id, (float) (Math.PI * 0.5));
                    }
                    mCharChangeActionIntMethod.invoke(null, id, ACT_FLYING);
                    mCharSetVelocityMethod.invoke(selfMChar, new Vector3f(0.62f, 0.04f, 0.0f));
                }
                playRomSound("SOUND_MCHAR_HERE_WE_GO");
                playRomFanfare("SEQ_EVENT_POWERUP", WING_CAP_DURATION_TICKS);
            }
        } catch (Throwable ignored) {
        }
    }

    public static int getWingCapTicksRemaining() {
        return wingCapTicksRemaining;
    }

    /** Enforces exact 1996 40-second Wing Cap duration with 5-second flashing expiry warning! */
    private static void updateWingCapTimer(Object selfMChar) {
        if (wingCapTicksRemaining <= 0 || mCharChangeStateMethod == null) {
            return;
        }
        wingCapTicksRemaining--;
        try {
            int id = mCharIdField.getInt(selfMChar);
            if (wingCapTicksRemaining <= 0) {
                mCharChangeStateMethod.invoke(null, id, MCHAR_NORMAL_CAP | MCHAR_CAP_ON_HEAD);
                musicHoldTicks = 0; // Resume stage BGM immediately!
            } else if (wingCapTicksRemaining <= WING_CAP_WARN_TICKS && wingCapTicksRemaining % 4 == 0) {
                // Authentic 5-second flashing cap warning before wings vanish!
                boolean flashOn = ((wingCapTicksRemaining / 4) % 2) == 0;
                int flags = flashOn
                        ? (MCHAR_NORMAL_CAP | MCHAR_WING_CAP | MCHAR_CAP_ON_HEAD)
                        : (MCHAR_NORMAL_CAP | MCHAR_CAP_ON_HEAD);
                mCharChangeStateMethod.invoke(null, id, flags);
            }
        } catch (Throwable ignored) {
        }
    }

    /**
     * Syncs active stage's exact 1996 N64 Water Boxes (and future Toxic Gas boxes for HMC) directly
     * into libsm64 via sm64_mChar_set_water_level / sm64_mChar_set_gas_level!
     */
    private static void updateNativeWaterAndGasLevel(LocalPlayer player, Sm64StageRegistry.StageDef stage, Object selfMChar) {
        if (mCharSetWaterLevelMethod == null && mCharSetGasLevelMethod == null) {
            return;
        }
        Sm64BinaryMesh mesh = Sm64BinaryMesh.getLevelMesh(stage.meshId());
        if (mesh == null || mesh.waterBoxes.length == 0) {
            return;
        }
        try {
            int id = mCharIdField.getInt(selfMChar);
            double sx = (player.getX() - stage.origin().x) * Sm64Dimension.SM64_SCALE;
            double sz = (player.getZ() - stage.origin().z) * Sm64Dimension.SM64_SCALE;
            int waterLevel = -11000;
            for (Sm64BinaryMesh.WaterBox wb : mesh.waterBoxes) {
                int minX = Math.min(wb.x1(), wb.x2());
                int maxX = Math.max(wb.x1(), wb.x2());
                int minZ = Math.min(wb.z1(), wb.z2());
                int maxZ = Math.max(wb.z1(), wb.z2());
                if (sx >= minX && sx <= maxX && sz >= minZ && sz <= maxZ) {
                    int n64Y = Math.round((float) (stage.origin().y * Sm64Dimension.SM64_SCALE + wb.y()));
                    if (n64Y > waterLevel) {
                        waterLevel = n64Y;
                    }
                }
            }
            if (waterLevel > -11000 && mCharSetWaterLevelMethod != null) {
                Object target = java.lang.reflect.Modifier.isStatic(mCharSetWaterLevelMethod.getModifiers())
                        ? null : libsm64Instance;
                mCharSetWaterLevelMethod.invoke(target, id, waterLevel);
            }
            if (mCharSetGasLevelMethod != null) {
                mCharSetGasLevelMethod.invoke(libsm64Instance, id, -11000);
            }
        } catch (Throwable ignored) {
        }
    }

    public static void moveDynamicSurfaceObject(int handle, Vec3 worldPos, float rxDeg, float ryDeg, float rzDeg) {
        if (!isDynamicCollisionReady() || !isSurfaceHandleAlive(handle)) {
            return;
        }
        try {
            float[] pos = new float[]{
                    (float) (worldPos.x * Sm64Dimension.SM64_SCALE),
                    (float) (worldPos.y * Sm64Dimension.SM64_SCALE),
                    (float) (worldPos.z * Sm64Dimension.SM64_SCALE)
            };
            float[] rot = new float[]{rxDeg, ryDeg, rzDeg};
            Object xform = objectTransformCtor.newInstance(pos, rot);
            surfaceObjectMoveMethod.invoke(libsm64Instance, handle, xform);
            // Mirror Retro64's CreateCompat: keep surfaceObjects.get(handle).transform updated in lockstep!
            if (libSurfaceObjectsField != null && surfObjTransformField != null) {
                Object mapObj = libSurfaceObjectsField.get(null);
                if (mapObj instanceof Map<?, ?> map) {
                    Object surfObj = map.get(handle);
                    if (surfObj != null) {
                        surfObjTransformField.set(surfObj, xform);
                    }
                }
            }
        } catch (Throwable ignored) {
        }
    }

    public static void deleteDynamicSurfaceObject(int handle) {
        if (!isSurfaceHandleAlive(handle)) {
            return;
        }
        try {
            surfaceObjectDeleteMethod.invoke(null, handle);
        } catch (Throwable ignored) {
        }
    }

    /** Triggers Mario's authentic 1996 Star Victory Dance animation! */
    public static void triggerStarDanceAnimation(boolean exitCourse) {
        ensureInit();
        if (!available || !isLibInitialized()) {
            return;
        }
        try {
            Object selfMChar = envSelfMCharField.get(null);
            if (selfMChar != null) {
                int id = mCharIdField.getInt(selfMChar);
                mCharChangeActionIntMethod.invoke(null, id, exitCourse ? ACT_STAR_DANCE_EXIT : ACT_STAR_DANCE_NO_EXIT);
            }
        } catch (Throwable ignored) {
        }
    }

    /**
     * Synchronously fires Mario out of a Launch Cannon with authentic 1996 ACT_SHOT_FROM_CANNON!
     * Fixes the cannon race condition where Mario hadn't re-activated after dismounting LaunchCannonEntity.
     */
    public static void fireFromCannon(Vec3 launchVel) {
        climbingTreeWorldPos = null;
        ensureInit();
        Minecraft mc = Minecraft.getInstance();
        if (!available || !isLibInitialized() || mc.player == null) {
            return;
        }
        try {
            Sm64StageRegistry.StageDef stage = Sm64StageRegistry.detectStage(mc.player.getX(), mc.player.getZ());
            ensureStageCollisionLoaded(stage);
            boolean isMario = Boolean.TRUE.equals(getIsMCharMethod.invoke(null, mc.player));
            Object selfMChar = envSelfMCharField.get(null);
            if (!isMario || selfMChar == null) {
                mCharOnMethod.invoke(null, mc.player);
                autoEnableCooldown = 10;
                selfMChar = envSelfMCharField.get(null);
            }
            if (selfMChar != null) {
                int id = mCharIdField.getInt(selfMChar);
                mCharTeleportVec3Method.invoke(selfMChar, mc.player.position());
                float faceRad = (float) Math.atan2(launchVel.x, launchVel.z);
                if (mCharSetAngleMethod != null) {
                    mCharSetAngleMethod.invoke(libsm64Instance, id, faceRad);
                }
                mCharChangeActionIntMethod.invoke(null, id, ACT_SHOT_FROM_CANNON);
                mCharSetVelocityMethod.invoke(selfMChar,
                        new Vector3f((float) launchVel.x, (float) launchVel.y, (float) launchVel.z));
                playRomSound("SOUND_MCHAR_YAHOO_WAHA_YIPPEE");
            }
        } catch (Throwable ignored) {
        }
    }

    public static void teleportMario(Vec3 dest) {
        climbingTreeWorldPos = null;
        ensureInit();
        if (!available || !isLibInitialized()) {
            return;
        }
        try {
            Sm64StageRegistry.StageDef destStage = Sm64StageRegistry.detectStage(dest.x, dest.z);
            ensureStageCollisionLoaded(destStage);
            Object selfMChar = envSelfMCharField.get(null);
            if (selfMChar != null) {
                mCharTeleportVec3Method.invoke(selfMChar, dest);
                mCharSetVelocityMethod.invoke(selfMChar, new Vector3f(0.0f, 0.0f, 0.0f));
            }
        } catch (Throwable ignored) {
        }
    }

    public static void launchMarioVelocity(Vec3 vel) {
        climbingTreeWorldPos = null;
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

    public static boolean playRomSound(String enumName) {
        ensureInit();
        if (!available || !isLibInitialized()) {
            return false;
        }
        Minecraft mc = Minecraft.getInstance();
        syncAudioVolume(mc);
        if (mc.options != null && mc.options.getSoundSourceVolume(SoundSource.MASTER) <= 0.001f) {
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

    public static boolean playRomFanfare(String seqEnumName, int holdTicks) {
        ensureInit();
        if (!available || !isLibInitialized()) {
            return false;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.options != null) {
            float master = mc.options.getSoundSourceVolume(SoundSource.MASTER);
            float music = mc.options.getSoundSourceVolume(SoundSource.MUSIC);
            if (master <= 0.001f || music <= 0.001f) {
                stopBackgroundMusic();
                syncAudioVolume(mc);
                return false;
            }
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
            syncAudioVolume(mc);
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }

    public static void stopBackgroundMusic() {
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
