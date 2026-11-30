package com.synota.core.client.skills;

import com.synota.core.SynotaCore;
import com.synota.core.config.SynotaConfig;
import com.synota.core.skills.PlayerSkillData;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.nbt.CompoundTag;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Client-side mirror of {@link PlayerSkillData} synchronized from the server.
 * Smoothly interpolates active ability cooldown ticks between packets and optionally
 * triggers the Roguelike Draft popup when {@code autoOpenSkillDraftOnLevelUp} is enabled.
 */
@Mod.EventBusSubscriber(modid = SynotaCore.MOD_ID, value = Dist.CLIENT)
public final class ClientSkillState {
    private static volatile PlayerSkillData currentData = new PlayerSkillData();
    private static volatile long lastSyncMs = 0L;
    private static volatile long lastLevelUpMs = 0L;
    private static final int[] clientCooldownRemaining = new int[]{0, 0};
    private static final int[] clientCooldownTotal = new int[]{1, 1};

    private ClientSkillState() {}

    public static PlayerSkillData getData() {
        return currentData;
    }

    public static long getLastSyncMs() {
        return lastSyncMs;
    }

    public static long getLastLevelUpMs() {
        return lastLevelUpMs;
    }

    public static int getCooldownRemainingTicks(int slot) {
        if (slot < 0 || slot >= PlayerSkillData.ACTIVE_SLOTS) return 0;
        return Math.max(0, clientCooldownRemaining[slot]);
    }

    public static int getCooldownTotalTicks(int slot) {
        if (slot < 0 || slot >= PlayerSkillData.ACTIVE_SLOTS) return 1;
        return Math.max(1, clientCooldownTotal[slot]);
    }

    public static void applySync(CompoundTag tag, boolean newlyLeveled) {
        PlayerSkillData parsed = PlayerSkillData.fromTag(tag);
        currentData = parsed;
        long now = Util.getMillis();
        lastSyncMs = now;
        for (int i = 0; i < PlayerSkillData.ACTIVE_SLOTS; i++) {
            clientCooldownRemaining[i] = parsed.getSyncedCooldownRemaining(i);
            clientCooldownTotal[i] = parsed.getSyncedCooldownTotal(i);
        }

        if (newlyLeveled) {
            lastLevelUpMs = now;
            if (SynotaConfig.CLIENT.autoOpenSkillDraftOnLevelUp.get()) {
                Minecraft mc = Minecraft.getInstance();
                if (mc.player != null && mc.screen == null && parsed.hasPendingDrafts()) {
                    mc.setScreen(new RoguelikeSkillScreen(true));
                }
            }
        }
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.isPaused()) return;
        for (int i = 0; i < PlayerSkillData.ACTIVE_SLOTS; i++) {
            if (clientCooldownRemaining[i] > 0) {
                clientCooldownRemaining[i]--;
            }
        }
    }

    @SubscribeEvent
    public static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        currentData = new PlayerSkillData();
        clientCooldownRemaining[0] = 0;
        clientCooldownRemaining[1] = 0;
        clientCooldownTotal[0] = 1;
        clientCooldownTotal[1] = 1;
        lastSyncMs = 0L;
        lastLevelUpMs = 0L;
    }
}
