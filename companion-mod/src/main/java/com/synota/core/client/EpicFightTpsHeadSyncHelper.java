package com.synota.core.client;

import com.synota.core.SynotaCore;
import com.synota.core.compat.PlayerReviveWaterFix;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.neoforged.fml.ModList;

import java.lang.reflect.Method;

/**
 * Resolves the effective head yaw/pitch that {@link LocalPlayer#sendPosition()} should transmit
 * to the server when Epic Fight's decoupled third-person (TPS) camera is active.
 *
 * <p>In Epic Fight 21.17 TPS mode, mouse look rotates {@code EpicFightCameraAPI.cameraYRot} /
 * {@code cameraXRot} without mutating {@code LocalPlayer.yRot} / {@code xRot}. Epic Fight's
 * {@code MixinPlayer} only rotates {@code yHeadRot} on the local client, so vanilla
 * {@code sendPosition()} sends zero rotation packets and every remote player sees the player's
 * head completely frozen while looking around.
 */
public final class EpicFightTpsHeadSyncHelper {
    private static volatile boolean reflectionInit = false;
    private static volatile boolean reflectionReady = false;

    private static Method cameraGetInstance;
    private static Method cameraIsTpsMode;
    private static Method cameraGetCameraYRot;
    private static Method cameraGetCameraXRot;

    private static Method capsGetEntityPatch;
    private static Class<?> localPlayerPatchCls;
    private static Method patchGetEntityState;
    private static Method stateTurningLocked;
    private static Method stateInaction;

    private EpicFightTpsHeadSyncHelper() {}

    /**
     * Pure helper for unit testing yaw sync eligibility.
     */
    public static float resolveSyncedYaw(
            boolean tpsMode,
            boolean standingStill,
            boolean turningLocked,
            boolean inaction,
            boolean sleeping,
            boolean bleeding,
            float entityYaw,
            float cameraYaw
    ) {
        if (!tpsMode || !standingStill || turningLocked || inaction || sleeping || bleeding) {
            return entityYaw;
        }
        return Float.isFinite(cameraYaw) ? cameraYaw : entityYaw;
    }

    /**
     * Pure helper for unit testing pitch sync eligibility.
     */
    public static float resolveSyncedPitch(
            boolean tpsMode,
            boolean turningLocked,
            boolean inaction,
            boolean sleeping,
            boolean bleeding,
            float entityPitch,
            float cameraPitch
    ) {
        if (!tpsMode || turningLocked || inaction || sleeping || bleeding) {
            return entityPitch;
        }
        return Float.isFinite(cameraPitch) ? Mth.clamp(cameraPitch, -90.0f, 90.0f) : entityPitch;
    }

    public static float resolveSendYRot(LocalPlayer player, float entityYaw) {
        if (player == null || player.isSleeping() || player.isPassenger() || !ensureReflection()) {
            return entityYaw;
        }
        try {
            Object api = cameraGetInstance.invoke(null);
            if (api == null || !Boolean.TRUE.equals(cameraIsTpsMode.invoke(api))) {
                return entityYaw;
            }
            boolean standingStill = Math.abs(player.xxa) < 1.0E-3f && Math.abs(player.zza) < 1.0E-3f;
            if (!standingStill) {
                return entityYaw;
            }
            boolean bleeding = PlayerReviveWaterFix.isPlayerBleeding(player);
            if (bleeding) {
                return entityYaw;
            }
            boolean[] lockFlags = queryActionLockFlags(player);
            float camYaw = ((Number) cameraGetCameraYRot.invoke(api)).floatValue();
            return resolveSyncedYaw(true, true, lockFlags[0], lockFlags[1], false, false, entityYaw, camYaw);
        } catch (Throwable ignored) {
            return entityYaw;
        }
    }

    public static float resolveSendXRot(LocalPlayer player, float entityPitch) {
        if (player == null || player.isSleeping() || player.isPassenger() || !ensureReflection()) {
            return entityPitch;
        }
        try {
            Object api = cameraGetInstance.invoke(null);
            if (api == null || !Boolean.TRUE.equals(cameraIsTpsMode.invoke(api))) {
                return entityPitch;
            }
            boolean bleeding = PlayerReviveWaterFix.isPlayerBleeding(player);
            if (bleeding) {
                return entityPitch;
            }
            boolean[] lockFlags = queryActionLockFlags(player);
            float camPitch = ((Number) cameraGetCameraXRot.invoke(api)).floatValue();
            return resolveSyncedPitch(true, lockFlags[0], lockFlags[1], false, false, entityPitch, camPitch);
        } catch (Throwable ignored) {
            return entityPitch;
        }
    }

    private static boolean[] queryActionLockFlags(LocalPlayer player) {
        boolean[] flags = new boolean[]{false, false};
        if (capsGetEntityPatch == null || localPlayerPatchCls == null
                || patchGetEntityState == null || stateTurningLocked == null || stateInaction == null) {
            return flags;
        }
        try {
            Object patch = capsGetEntityPatch.invoke(null, player, localPlayerPatchCls);
            if (patch == null) return flags;
            Object state = patchGetEntityState.invoke(patch);
            if (state == null) return flags;
            flags[0] = Boolean.TRUE.equals(stateTurningLocked.invoke(state));
            flags[1] = Boolean.TRUE.equals(stateInaction.invoke(state));
        } catch (Throwable ignored) {
        }
        return flags;
    }

    private static boolean ensureReflection() {
        if (reflectionInit) return reflectionReady;
        synchronized (EpicFightTpsHeadSyncHelper.class) {
            if (reflectionInit) return reflectionReady;
            reflectionInit = true;
            if (!ModList.get().isLoaded("epicfight")) return false;
            try {
                Class<?> apiCls = Class.forName("yesman.epicfight.api.client.camera.EpicFightCameraAPI");
                cameraGetInstance = apiCls.getMethod("getInstance");
                cameraIsTpsMode = apiCls.getMethod("isTPSMode");
                cameraGetCameraYRot = apiCls.getMethod("getCameraYRot");
                cameraGetCameraXRot = apiCls.getMethod("getCameraXRot");

                try {
                    Class<?> capsCls = Class.forName("yesman.epicfight.world.capabilities.EpicFightCapabilities");
                    Class<?> lppCls = Class.forName("yesman.epicfight.client.world.capabilites.entitypatch.player.LocalPlayerPatch");
                    Class<?> lepCls = Class.forName("yesman.epicfight.world.capabilities.entitypatch.LivingEntityPatch");
                    Class<?> stateCls = Class.forName("yesman.epicfight.api.animation.types.EntityState");
                    capsGetEntityPatch = capsCls.getMethod("getEntityPatch", Entity.class, Class.class);
                    localPlayerPatchCls = lppCls;
                    patchGetEntityState = lepCls.getMethod("getEntityState");
                    stateTurningLocked = stateCls.getMethod("turningLocked");
                    stateInaction = stateCls.getMethod("inaction");
                } catch (Throwable ignored) {
                }

                reflectionReady = true;
            } catch (Throwable t) {
                SynotaCore.LOGGER.debug("[Synota] EpicFight TPS head sync reflection unavailable: {}", t.getMessage());
            }
            return reflectionReady;
        }
    }
}
