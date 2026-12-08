package com.synota.core.client;

import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

import java.lang.invoke.MethodHandle;

import static org.junit.jupiter.api.Assertions.*;

class RollingDownSwimBridgeTest {

    public static final class DummyRollingSwimMod {
        static boolean rolling = true;

        public static boolean shouldRoll() {
            return rolling;
        }

        public static Vector3f movementInputToVelocity(LocalPlayer player, Vector3f input, float speed) {
            // Simulate pitched vertical ascent vector
            return new Vector3f(input.x * speed, 0.5f * speed, input.z * speed);
        }
    }

    @Test
    void resolvesHandlesAndReturns3DVelocityOnlyWhenRolling() throws Throwable {
        MethodHandle[] handles = RollingDownSwimBridge.resolveHandles(DummyRollingSwimMod.class);
        assertEquals(2, handles.length);

        DummyRollingSwimMod.rolling = true;
        Vec3 active = RollingDownSwimBridge.invokeHandles(handles[0], handles[1], null, new Vec3(0.0, 0.0, 1.0), 0.04f);
        assertNotNull(active);
        assertEquals(0.02, active.y, 1e-5, "3D underwater swim velocity must preserve vertical Y movement");
        assertEquals(0.04, active.z, 1e-5);

        DummyRollingSwimMod.rolling = false;
        Vec3 inactive = RollingDownSwimBridge.invokeHandles(handles[0], handles[1], null, new Vec3(0.0, 0.0, 1.0), 0.04f);
        assertNull(inactive, "Bridge must return null when Rolling Down in the Deep is inactive so Epic Fight handles movement normally");
    }
}
