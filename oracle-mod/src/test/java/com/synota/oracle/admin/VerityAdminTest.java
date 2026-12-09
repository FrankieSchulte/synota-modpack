package com.synota.oracle.admin;

import com.synota.oracle.prompt.VerityReplyParser;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class VerityAdminTest {

    @Test
    void balancedBracketParserPreservesSelectorsAndItemComponents() {
        String raw = "[happy] Calling down the sky laser and your shiny sword! "
                + "[action:strike:120 64 -300] "
                + "[action:spawn:minecraft:creeper 100 ShyLove 10] "
                + "[action:cmd:give Frankie minecraft:diamond_sword[minecraft:enchantments={levels:{\"minecraft:sharpness\":5,\"minecraft:unbreaking\":3}}] 1] "
                + "[action:cmd:effect give @a[distance=..25] minecraft:speed 120 4] "
                + "[action:follow]";

        VerityReplyParser.ParsedReply parsed = VerityReplyParser.parse(raw);

        assertEquals("happy", parsed.expression());
        assertEquals("Calling down the sky laser and your shiny sword!", parsed.cleanText());
        assertEquals(5, parsed.actions().size());

        assertEquals(VerityReplyParser.ActionType.ADMIN_STRIKE, parsed.actions().get(0).type());
        assertEquals("120 64 -300", parsed.actions().get(0).value());
        assertTrue(parsed.actions().get(0).type().isAdminOnly());

        assertEquals(VerityReplyParser.ActionType.ADMIN_SPAWN, parsed.actions().get(1).type());
        assertEquals("minecraft:creeper 100 ShyLove 10", parsed.actions().get(1).value());

        assertEquals(VerityReplyParser.ActionType.ADMIN_CMD, parsed.actions().get(2).type());
        assertEquals(
                "give Frankie minecraft:diamond_sword[minecraft:enchantments={levels:{\"minecraft:sharpness\":5,\"minecraft:unbreaking\":3}}] 1",
                parsed.actions().get(2).value()
        );

        assertEquals(VerityReplyParser.ActionType.ADMIN_CMD, parsed.actions().get(3).type());
        assertEquals("effect give @a[distance=..25] minecraft:speed 120 4", parsed.actions().get(3).value());

        assertEquals(VerityReplyParser.ActionType.FOLLOW, parsed.actions().get(4).type());
        assertFalse(parsed.actions().get(4).type().isAdminOnly());
    }

    @Test
    void commandValidatorAllowsSafeCommandsAndBlocksDangerousOrNestedChains() {
        assertTrue(VerityAdminExecutor.validateCommand("/give Frankie minecraft:diamond 64").allowed());
        assertEquals("give Frankie minecraft:diamond 64",
                VerityAdminExecutor.validateCommand("/give Frankie minecraft:diamond 64").normalizedCommand());
        assertTrue(VerityAdminExecutor.validateCommand("effect give ShyLove minecraft:levitation 10 2").allowed());
        assertTrue(VerityAdminExecutor.validateCommand("summon minecraft:lightning_bolt 10 64 -20").allowed());
        assertTrue(VerityAdminExecutor.validateCommand("execute as @a[distance=..20] at @s run particle minecraft:flame ~ ~1 ~ 0.5 0.5 0.5 0.05 20").allowed());
        assertTrue(VerityAdminExecutor.validateCommand("weather thunder").allowed());
        assertTrue(VerityAdminExecutor.validateCommand("time set midnight").allowed());

        // Server lifecycle & privilege escalation commands must be blocked
        assertFalse(VerityAdminExecutor.validateCommand("stop").allowed());
        assertFalse(VerityAdminExecutor.validateCommand("/stop").allowed());
        assertFalse(VerityAdminExecutor.validateCommand("minecraft:stop").allowed());
        assertFalse(VerityAdminExecutor.validateCommand("op Hacker").allowed());
        assertFalse(VerityAdminExecutor.validateCommand("deop Frankie").allowed());
        assertFalse(VerityAdminExecutor.validateCommand("ban ShyLove").allowed());
        assertFalse(VerityAdminExecutor.validateCommand("kick ShyLove").allowed());
        assertFalse(VerityAdminExecutor.validateCommand("whitelist off").allowed());
        assertFalse(VerityAdminExecutor.validateCommand("reload").allowed());
        assertFalse(VerityAdminExecutor.validateCommand("save-off").allowed());
        assertFalse(VerityAdminExecutor.validateCommand("datapack disable vanilla").allowed());

        // Nested execute ... run bypass attempts must also be blocked
        assertFalse(VerityAdminExecutor.validateCommand("execute as @a run stop").allowed());
        assertFalse(VerityAdminExecutor.validateCommand("execute at @p run execute as @s run op Hacker").allowed());
        assertFalse(VerityAdminExecutor.validateCommand("execute run minecraft:ban Someone").allowed());

        // Verity/Oracle self-escalation & secret commands must be blocked
        assertFalse(VerityAdminExecutor.validateCommand("verity admin Hacker").allowed());
        assertFalse(VerityAdminExecutor.validateCommand("oracle admin revoke Frankie").allowed());
        assertFalse(VerityAdminExecutor.validateCommand("oracle setkey leaked_key").allowed());
        assertFalse(VerityAdminExecutor.validateCommand("execute run verity admin Hacker").allowed());

        // Control chars / empty rejected
        assertFalse(VerityAdminExecutor.validateCommand("   ").allowed());
        assertFalse(VerityAdminExecutor.validateCommand("time set day\nstop").allowed());
    }

    @Test
    void savedDataPersistsGrantsPromotesPendingNamesAndDefaultsOff() {
        VerityAdminManager.VerityAdminSavedData data = new VerityAdminManager.VerityAdminSavedData();
        UUID frankieId = UUID.randomUUID();
        UUID opWithoutGrant = UUID.randomUUID();

        // Default OFF for everyone (even an OP player who wasn't explicitly granted)
        assertFalse(data.isAdminAndReconcile(opWithoutGrant, "SomeOp"));

        // Grant by UUID
        assertTrue(data.addByUuid(frankieId, "Frankie"));
        assertFalse(data.addByUuid(frankieId, "Frankie")); // idempotent
        assertTrue(data.isAdminAndReconcile(frankieId, "Frankie"));

        // Pending offline username grant promotes automatically on login
        UUID shyId = UUID.randomUUID();
        assertTrue(data.addPendingName("ShyLove"));
        assertTrue(data.isAdminAndReconcile(shyId, "ShyLove"));
        assertTrue(data.snapshotPendingNames().isEmpty());
        assertTrue(data.snapshotByUuid().containsKey(shyId));

        // Round-trip NBT save/load
        CompoundTag saved = data.save(new CompoundTag(), null);
        VerityAdminManager.VerityAdminSavedData reloaded = VerityAdminManager.VerityAdminSavedData.load(saved, null);
        assertTrue(reloaded.isAdminAndReconcile(frankieId, "Frankie"));
        assertTrue(reloaded.isAdminAndReconcile(shyId, "ShyLove"));
        assertFalse(reloaded.isAdminAndReconcile(opWithoutGrant, "SomeOp"));

        // Revoke removes cleanly
        assertTrue(reloaded.removeByUuidOrName(shyId, "ShyLove"));
        assertFalse(reloaded.isAdminAndReconcile(shyId, "ShyLove"));
    }
}
