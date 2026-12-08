package com.synota.core.compat;

import com.synota.core.client.EpicFightTpsHeadSyncHelper;
import com.synota.core.client.PlayerReviveClientFixes;
import com.synota.core.client.SynotaSettingsMigration;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class MultiplayerCombatAndReviveFixesTest {

    @Test
    void epicFightV15MigrationRepairsLegacyEnumsAndAdaptiveMining() {
        String broken = """
                [ingame]
                \tkey_conflict_resolve_scope = "INTERACTION_AND_ITEMUSE"
                \tpreference_work = "SWITCHING_MODE"
                \tcombat_preferred_items = ["minecraft:air", "minecraft:iron_sword"]
                \t[ingame.camera]
                \t\tcamera_mode = "WHEN_AIMING"
                """;
        String fixed = SynotaSettingsMigration.rewriteEpicFightClientTomlV15(broken);
        assertTrue(fixed.contains("key_conflict_resolve_scope = \"INTERACTION_AND_ITEM_USE\""));
        assertTrue(fixed.contains("preference_work = \"ADAPTIVE\""));
        assertTrue(fixed.contains("camera_mode = \"ON_AIMING\""));
        assertFalse(fixed.contains("\"minecraft:air\""));
        assertTrue(fixed.contains("\"minecraft:iron_sword\""));

        // Also handles trailing minecraft:air cleanly without leaving trailing commas
        String trailingAir = "combat_preferred_items = [\"minecraft:iron_sword\", \"minecraft:air\"]\n";
        assertEquals("combat_preferred_items = [\"minecraft:iron_sword\"]\n",
                SynotaSettingsMigration.rewriteEpicFightClientTomlV15(trailingAir));
    }

    @Test
    void tpsHeadSyncResolvesYawAndPitchSafely() {
        // Standing still in TPS mode: syncs camera yaw & pitch
        assertEquals(125.0f, EpicFightTpsHeadSyncHelper.resolveSyncedYaw(true, true, false, false, false, false, 10.0f, 125.0f), 1e-4f);
        assertEquals(-35.0f, EpicFightTpsHeadSyncHelper.resolveSyncedPitch(true, false, false, false, false, 0.0f, -35.0f), 1e-4f);

        // Walking in TPS mode: preserves movement body yaw while still syncing vertical pitch
        assertEquals(10.0f, EpicFightTpsHeadSyncHelper.resolveSyncedYaw(true, false, false, false, false, false, 10.0f, 125.0f), 1e-4f);
        assertEquals(42.0f, EpicFightTpsHeadSyncHelper.resolveSyncedPitch(true, false, false, false, false, 0.0f, 42.0f), 1e-4f);

        // Locked turning, inaction, bleeding, sleeping, or non-TPS: falls back to entity angles
        assertEquals(10.0f, EpicFightTpsHeadSyncHelper.resolveSyncedYaw(false, true, false, false, false, false, 10.0f, 125.0f), 1e-4f);
        assertEquals(10.0f, EpicFightTpsHeadSyncHelper.resolveSyncedYaw(true, true, true, false, false, false, 10.0f, 125.0f), 1e-4f);
        assertEquals(10.0f, EpicFightTpsHeadSyncHelper.resolveSyncedYaw(true, true, false, true, false, false, 10.0f, 125.0f), 1e-4f);
        assertEquals(10.0f, EpicFightTpsHeadSyncHelper.resolveSyncedYaw(true, true, false, false, false, true, 10.0f, 125.0f), 1e-4f);
        assertEquals(90.0f, EpicFightTpsHeadSyncHelper.resolveSyncedPitch(true, false, false, false, false, 0.0f, 120.0f), 1e-4f);
        assertEquals(5.0f, EpicFightTpsHeadSyncHelper.resolveSyncedYaw(true, true, false, false, false, false, 5.0f, Float.NaN), 1e-4f);
    }

    @Test
    void playerReviveServerWatchdogAndHelperValidation() {
        assertEquals(1, PlayerReviveServerFixes.nextStalledTicks(600, 0.0f, 600, 0.0f, 0));
        assertEquals(0, PlayerReviveServerFixes.nextStalledTicks(600, 0.0f, 599, 0.0f, 20));
        assertEquals(0, PlayerReviveServerFixes.nextStalledTicks(600, 0.0f, 600, 1.0f, 20));

        // Valid helper within range
        assertFalse(PlayerReviveServerFixes.isHelperInvalid(false, false, true, false, false, true, 2.5, 3.0));
        // Out of range, cross-dimension, dead, bleeding, or removed
        assertTrue(PlayerReviveServerFixes.isHelperInvalid(false, false, true, false, false, true, 4.1, 3.0));
        assertTrue(PlayerReviveServerFixes.isHelperInvalid(false, false, true, false, false, false, 1.0, 3.0));
        assertTrue(PlayerReviveServerFixes.isHelperInvalid(false, false, false, false, false, true, 1.0, 3.0));
        assertTrue(PlayerReviveServerFixes.isHelperInvalid(false, false, true, false, true, true, 1.0, 3.0));
        assertTrue(PlayerReviveServerFixes.isHelperInvalid(false, true, true, false, false, true, 1.0, 3.0));
    }

    @Test
    void playerReviveClientHelpHudDismissesWhenTargetInvalidOrOutOfRange() {
        // Actively reviving a bleeding teammate within range -> keep HUD visible
        assertFalse(PlayerReviveClientFixes.shouldClearHelpHud(
                true, true, true, false, false,
                true, false, true, true,
                2.2, 3.0
        ));

        // Walked away past maxDistance + grace -> dismiss immediately
        assertTrue(PlayerReviveClientFixes.shouldClearHelpHud(
                true, true, true, false, false,
                true, false, true, true,
                4.2, 3.0
        ));

        // Target finished reviving or died -> dismiss immediately
        assertTrue(PlayerReviveClientFixes.shouldClearHelpHud(
                true, true, true, false, false,
                true, false, true, false,
                1.5, 3.0
        ));
        assertTrue(PlayerReviveClientFixes.shouldClearHelpHud(
                true, true, true, false, false,
                false, false, false, false,
                Double.POSITIVE_INFINITY, 3.0
        ));

        // Rescuer went down themselves -> dismiss immediately
        assertTrue(PlayerReviveClientFixes.shouldClearHelpHud(
                true, true, true, false, true,
                true, false, true, true,
                1.5, 3.0
        ));

        // Inactive HUD -> no-op
        assertFalse(PlayerReviveClientFixes.shouldClearHelpHud(
                false, false, false, false, false,
                false, false, false, false,
                99.0, 3.0
        ));
    }
}
