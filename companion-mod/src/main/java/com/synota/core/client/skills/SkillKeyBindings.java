package com.synota.core.client.skills;

import com.mojang.blaze3d.platform.InputConstants;
import com.synota.core.SynotaCore;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.settings.KeyConflictContext;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;

import java.lang.reflect.Method;
import java.util.Optional;

/**
 * Registers the Combat Mastery keybinding (K) and provides a reflection bridge
 * to open Pufferfish's Life Skills screen (Mining / Farming / Exploration).
 */
public final class SkillKeyBindings {
    public static final String CATEGORY = "key.categories.synota_core";

    public static final KeyMapping OPEN_SKILLS = new KeyMapping(
            "key.synota_core.open_skills",
            KeyConflictContext.IN_GAME,
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_K,
            CATEGORY
    );

    private SkillKeyBindings() {}

    public static String shortKeyLabel(KeyMapping mapping) {
        if (mapping == null) return "?";
        String label = mapping.getTranslatedKeyMessage().getString();
        if (label == null || label.isBlank()) return "?";
        return label.length() > 5 ? label.substring(0, 5) : label;
    }

    public static boolean openPufferfishLifeSkills() {
        try {
            Class<?> cls = Class.forName("net.puffish.skillsmod.client.SkillsClientMod");
            Method getInst = cls.getMethod("getInstance");
            Object inst = getInst.invoke(null);
            if (inst == null) return false;
            Method openScreen = cls.getMethod("openScreen", Optional.class);
            openScreen.invoke(inst, Optional.empty());
            return true;
        } catch (Throwable t) {
            SynotaCore.LOGGER.debug("Could not open Pufferfish Life Skills screen: {}", t.toString());
            return false;
        }
    }

    @Mod.EventBusSubscriber(modid = SynotaCore.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
    public static final class ModBusRegistrar {
        @SubscribeEvent
        public static void onRegisterKeyMappings(RegisterKeyMappingsEvent event) {
            event.register(OPEN_SKILLS);
        }
    }

    @Mod.EventBusSubscriber(modid = SynotaCore.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
    public static final class ForgeInputHandler {
        @SubscribeEvent
        public static void onClientTick(TickEvent.ClientTickEvent event) {
            if (event.phase != TickEvent.Phase.END) return;
            Minecraft mc = Minecraft.getInstance();
            if (mc.player == null || mc.screen != null) return;

            while (OPEN_SKILLS.consumeClick()) {
                boolean hasPending = ClientSkillState.getData().hasPendingDrafts();
                mc.setScreen(new RoguelikeSkillScreen(hasPending));
            }
        }
    }
}
