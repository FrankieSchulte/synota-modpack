package com.synota.core.client;

import com.synota.core.SynotaCore;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;

/**
 * Bridges Rolling Down in the Deep's 3D underwater swimming velocity across Epic Fight's
 * {@code MixinLocalPlayer.moveRelative} override.
 *
 * <p>Epic Fight overrides {@code LocalPlayer.moveRelative(float, Vec3)} without calling
 * {@code super.moveRelative(...)}, routing movement through
 * {@code EpicFightCameraAPI.getRelativeMove(Vec3, float)} (2D horizontal X/Z only).
 * Rolling Down in the Deep injects its 3D pitch/roll/Space/Shift swimming movement into
 * {@code Entity.moveRelative} while cancelling vanilla vertical swim hooks ({@code jumpInFluid},
 * {@code sinkInFluid}, swim gravity, and {@code Player.travel} Y-velocity), which left players
 * locked to a constant Y level underwater whenever both mods were active.
 */
public final class RollingDownSwimBridge {
    private static final String RDITD_CLASS = "dev.enjarai.rollingdowninthedeep.RollingDownInTheDeep";

    private static volatile boolean initialized = false;
    private static volatile MethodHandle shouldRollHandle = null;
    private static volatile MethodHandle movementInputToVelocityHandle = null;

    private RollingDownSwimBridge() {}

    /**
     * Returns Rolling Down in the Deep's 3D relative swim velocity vector when active, or
     * {@code null} to fall through to Epic Fight's standard horizontal {@code getRelativeMove}.
     */
    public static Vec3 tryComputeRollingSwimVelocity(Vec3 relative, float amount) {
        if (relative == null) {
            return null;
        }
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) {
            return null;
        }
        ensureInitialized();
        return invokeHandles(shouldRollHandle, movementInputToVelocityHandle, player, relative, amount);
    }

    static Vec3 invokeHandles(
            MethodHandle shouldRoll,
            MethodHandle toVel,
            LocalPlayer player,
            Vec3 relative,
            float amount
    ) {
        if (shouldRoll == null || toVel == null || relative == null) {
            return null;
        }
        try {
            if (!(boolean) shouldRoll.invokeExact()) {
                return null;
            }
            Vector3f out = (Vector3f) toVel.invokeExact(player, relative.toVector3f(), amount);
            return out != null ? new Vec3(out) : null;
        } catch (Throwable ignored) {
            return null;
        }
    }

    static MethodHandle[] resolveHandles(Class<?> hostClass) throws NoSuchMethodException, IllegalAccessException {
        MethodHandles.Lookup lookup = MethodHandles.publicLookup();
        MethodHandle shouldRoll = lookup.findStatic(
                hostClass,
                "shouldRoll",
                MethodType.methodType(boolean.class)
        );
        MethodHandle toVel = lookup.findStatic(
                hostClass,
                "movementInputToVelocity",
                MethodType.methodType(Vector3f.class, LocalPlayer.class, Vector3f.class, float.class)
        );
        return new MethodHandle[]{shouldRoll, toVel};
    }

    private static void ensureInitialized() {
        if (initialized) {
            return;
        }
        synchronized (RollingDownSwimBridge.class) {
            if (initialized) {
                return;
            }
            try {
                Class<?> cls = Class.forName(RDITD_CLASS);
                MethodHandle[] handles = resolveHandles(cls);
                shouldRollHandle = handles[0];
                movementInputToVelocityHandle = handles[1];
                SynotaCore.LOGGER.info(
                        "[Synota] Bridged Rolling Down in the Deep 3D swim velocity across Epic Fight moveRelative."
                );
            } catch (ClassNotFoundException ignored) {
                // Rolling Down in the Deep not installed — remain silently inactive
            } catch (Throwable t) {
                SynotaCore.LOGGER.warn(
                        "[Synota] Could not bind Rolling Down in the Deep swim bridge: {}",
                        t.toString()
                );
            } finally {
                initialized = true;
            }
        }
    }
}
