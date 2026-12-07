package com.synota.core.compat;

import org.junit.jupiter.api.Test;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;

import static org.junit.jupiter.api.Assertions.*;

class EpicFightModeEnforcerLookupTest {

    public static final class DummyCapHost {
        public static String serverSafeMethod(String input) {
            return "ok:" + input;
        }
    }

    @Test
    void methodHandleFindStaticResolvesExactDescriptorCleanly() throws Throwable {
        MethodHandle mh = MethodHandles.publicLookup().findStatic(
                DummyCapHost.class,
                "serverSafeMethod",
                MethodType.methodType(String.class, String.class)
        );
        assertNotNull(mh);
        assertEquals("ok:test", (String) mh.invoke("test"));
    }
}
