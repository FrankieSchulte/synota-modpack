package com.synota.core.client;

/**
 * Legacy Forge 1.20.1 client-only DisplayTest fix.
 *
 * <p>NeoForge 1.21.1 removed {@code IExtensionPoint.DisplayTest} and handles client-only
 * mod networking compatibility via optional payload negotiation natively, so this class is
 * intentionally a documented no-op.
 */
public final class ClientModListDisplayTestFix {
    private ClientModListDisplayTestFix() {}

    public static void apply() {
        // No-op on NeoForge 1.21.1 (IExtensionPoint.DisplayTest removed upstream).
    }
}
