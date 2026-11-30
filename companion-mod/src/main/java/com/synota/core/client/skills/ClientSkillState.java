package com.synota.core.client.skills;

import com.synota.core.SynotaCore;
import com.synota.core.config.SynotaConfig;
import com.synota.core.skills.PlayerSkillData;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.nbt.CompoundTag;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Client-side mirror of {@link PlayerSkillData} synchronized from the server.
 */
@Mod.EventBusSubscriber(modid = SynotaCore.MOD_ID, value = Dist.CLIENT)
public final class ClientSkillState {
    private static volatile PlayerSkillData currentData = new PlayerSkillData();
    private static volatile long lastSyncMs = 0L;
    private static volatile long lastLevelUpMs = 0L;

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

    public static void applySync(CompoundTag tag, boolean newlyLeveled) {
        PlayerSkillData parsed = PlayerSkillData.fromTag(tag);
        currentData = parsed;
        long now = Util.getMillis();
        lastSyncMs = now;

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
    public static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        currentData = new PlayerSkillData();
        lastSyncMs = 0L;
        lastLevelUpMs = 0L;
    }
}
